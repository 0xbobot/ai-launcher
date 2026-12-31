package com.bobot.ailauncher.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.bobot.ailauncher.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import com.bobot.ailauncher.ui.island.IslandToasts

/** OTA 版本信息（来自正式/测试双通道 manifest，见 OtaUpdater 通道说明） */
data class OtaInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String,
    val forceUpdate: Boolean = false,
    val prerelease: Boolean = false, // v0.68.80：测试版标记（publish-ota 的 prerelease 输入写入）
    /** v0.68.89：发布时对最终 APK 算出的 SHA-256（小写 hex）；旧 manifest 无此字段时为空串，下载端跳过该项校验 */
    val sha256: String = ""
)

/** OTA 检查结果：设置页手动检查需要区分"无更新"和"检查失败" */
sealed interface OtaCheckResult {
    data class UpdateAvailable(val info: OtaInfo) : OtaCheckResult
    data object UpToDate : OtaCheckResult
    data object Failed : OtaCheckResult
}

/**
 * 自动 OTA 升级：版本 manifest 托管在 Bob 的 GitHub Pages，正式/测试
 * 双通道两个文件，互不覆盖（2026-12-31 Bob 批拆通道；此前共用一个
 * update.json，测试版一发就把正式版的网站下载地址冲成 GitHub 链接，
 * 而 GitHub 很多人访问不了）：
 * - 正式通道 update.json：只由正式版发布（publish-ota prerelease=false）
 *   写入，apkUrl 永远是网站域名 bobot.is-a.dev；
 * - 测试通道 update-test.json：只由测试版发布（prerelease=true）写入，
 *   apkUrl 走 GitHub Releases 直链。
 * App 按「加入测试计划」开关选通道：关着只读正式通道；开着两个都读、
 * 取 versionCode 高的那个（正式版刚发、比最新测试版还新时，测试用户
 * 也能升到正式版，不必等下一版测试包）。
 * 全部网络请求在 Dispatchers.IO，异常一律吞掉（检查更新失败不打扰用户）。
 */
object OtaUpdater {
    internal const val FORMAL_UPDATE_URL =
        "https://bobot.is-a.dev/ai-launcher/update.json"
    internal const val TEST_UPDATE_URL =
        "https://bobot.is-a.dev/ai-launcher/update-test.json"
    private const val PREFS = "ota"
    private const val KEY_LAST_CHECK = "last_check"
    private const val KEY_INSTALL_PROMPTED = "install_prompted"
    private const val KEY_TARGET_VERSION = "target_version"
    private const val KEY_LAST_RUN_VERSION = "last_run_version"
    // v0.68.80：测试版开关（prerelease 包只推给 opt-in 用户）
    private const val KEY_BETA_OPT_IN = "beta_opt_in"
    // v0.65.6：下载完整性——只有 verified 完整的包才允许安装。
    // 背景：锁屏中断下载后残留 partial 文件，shouldPromptInstall 误判为已下好，
    // onResume 直接弹安装 → "解析程序包时出现问题"。
    private const val KEY_DOWNLOAD_COMPLETE = "download_complete"
    private const val KEY_EXPECTED_SIZE = "expected_size"
    private const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
    const val APK_FILE_NAME = "ai-launcher-update.apk"

    /**
     * v0.64.2：最新发现的可更新版本（自动检查写入），智能卡片的升级卡
     * （第四十五批）读取展示；设置页手动检查发现新版时也写入（见
     * SettingsScreen）。更新后（versionCode 追上）调用 clearAvailable()
     * 清掉（onAppUpgraded 里做）。
     */
    val latestAvailable = MutableStateFlow<OtaInfo?>(null)

    /** 当前下载目标版本（markDownloadStart/markDownloadComplete 写入；
     * 0＝没有下载过）。升级卡的状态机用它判断下载器里的状态是不是
     * 本卡这一版的（见 updateDownloadPhase）。 */
    fun downloadTargetVersion(context: Context): Int =
        prefs(context).getInt(KEY_TARGET_VERSION, 0)

    /** 清掉最新发现的可更新版本（装上新版后调：卡片即消失）。 */
    fun clearAvailable() {
        latestAvailable.value = null
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 有新版返回 OtaInfo，否则 null（无更新或任何失败） */
    suspend fun checkForUpdate(context: Context): OtaInfo? =
        (checkForUpdateResult(context) as? OtaCheckResult.UpdateAvailable)?.info

    /**
     * manifest GET 共用（双通道检查 + 正式版档案刷新）：
     * 10 秒超时 GET，失败（非 2xx／空体／异常）返回 null，调用方按失败处理。
     */
    private fun fetchManifestText(url: String): String? {
        return try {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }

    /** 按「加入测试计划」开关选要读的通道 manifest（纯函数，供单测）。 */
    internal fun manifestUrlsFor(betaOptIn: Boolean): List<String> =
        if (betaOptIn) listOf(TEST_UPDATE_URL, FORMAL_UPDATE_URL)
        else listOf(FORMAL_UPDATE_URL)

    /**
     * 双通道结果合并（纯函数，供单测）：有新版取 versionCode 最高的；
     * 都没有新版时，只要有一个通道明确答了「已最新」就算已最新
     * （另一个通道网络失败不把结论拖成检查失败）；全失败才算失败。
     */
    internal fun combineChannelResults(
        results: List<OtaCheckResult>
    ): OtaCheckResult {
        val available = results
            .filterIsInstance<OtaCheckResult.UpdateAvailable>()
            .maxByOrNull { it.info.versionCode }
        if (available != null) return available
        if (results.any { it is OtaCheckResult.UpToDate }) {
            return OtaCheckResult.UpToDate
        }
        return OtaCheckResult.Failed
    }

    suspend fun checkForUpdateResult(context: Context): OtaCheckResult =
        withContext(Dispatchers.IO) {
            val betaOptIn = isBetaOptIn(context)
            val results = manifestUrlsFor(betaOptIn).map { url ->
                val body = fetchManifestText(url)
                if (body == null) OtaCheckResult.Failed
                else evaluateManifest(body, BuildConfig.VERSION_CODE, betaOptIn)
            }
            combineChannelResults(results)
        }

    /**
     * 体检批D ⑥：manifest 判定纯函数接缝——把通道 manifest 文本判成检查结果，
     * 网络与 Context 读开关留在 [checkForUpdateResult] 外层，本函数只做
     * 解析 + 版本比较 + prerelease 门控，供 JVM 单测覆盖（行为与原内联实现等价：
     * JSON 坏 → Failed；版本号不大于当前 → UpToDate；有新版但 apkUrl 空 → Failed）。
     */
    internal fun evaluateManifest(
        body: String,
        currentVersionCode: Int,
        betaOptIn: Boolean
    ): OtaCheckResult {
        val json = try {
            JSONObject(body)
        } catch (e: Exception) {
            return OtaCheckResult.Failed
        }
        val remoteCode = json.optInt("versionCode", 0)
        if (remoteCode <= 0 || remoteCode <= currentVersionCode) {
            return OtaCheckResult.UpToDate
        }
        val apkUrl = json.optString("apkUrl", "")
        if (apkUrl.isBlank()) return OtaCheckResult.Failed
        val info = OtaInfo(
            versionCode = remoteCode,
            versionName = json.optString("versionName", ""),
            apkUrl = apkUrl,
            changelog = json.optString("changelog", "")
                .ifBlank { "修复了一些问题，体验更顺了" },
            forceUpdate = json.optBoolean("forceUpdate", false),
            prerelease = json.optBoolean("prerelease", false),
            sha256 = json.optString("sha256", "")
        )
        // v0.68.80：测试版只推给开了"加入测试计划"开关的用户；
        // 未开启则视为无更新。双通道拆分后正式通道本不该出现
        // prerelease 包，这道门控留作兜底（文件写错也不推给正式用户）
        if (info.prerelease && !betaOptIn) {
            return OtaCheckResult.UpToDate
        }
        return OtaCheckResult.UpdateAvailable(info)
    }

    /** 每天最多自动检查一次 */
    fun shouldAutoCheck(context: Context): Boolean {
        val last = prefs(context).getLong(KEY_LAST_CHECK, 0L)
        return System.currentTimeMillis() - last > CHECK_INTERVAL_MS
    }

    // 正式版最新版本档案（2026-11-14 测试计划副文用）：网站正式版从
    // 1.0 起归档在 releases/latest.json。测试轨道最新版 = 测试通道
    // update-test.json 的 versionName（经检查结果复用）；正式轨道
    // 最新版 = 这个档案文件的 versionName。
    private const val FORMAL_MANIFEST_URL =
        "https://bobot.is-a.dev/ai-launcher/releases/latest.json"
    private const val KEY_FORMAL_VERSION_CODE = "formal_version_code"
    private const val KEY_FORMAL_VERSION_NAME = "formal_version_name"

    /**
     * 正式版档案解析（纯函数，供 JVM 单测覆盖）：只要 versionCode（>0）
     * 与 versionName（非空）；apkUrl/sha256 只是档案内容，副文不用，
     * 缺了也不影响。坏 JSON / 缺字段返回 null，调用方走兜底通用句。
     */
    internal fun parseFormalLatest(body: String): OtaInfo? {
        val json = try {
            JSONObject(body)
        } catch (e: Exception) {
            return null
        }
        val code = json.optInt("versionCode", 0)
        val name = json.optString("versionName", "")
        if (code <= 0 || name.isBlank()) return null
        return OtaInfo(
            versionCode = code,
            versionName = name,
            apkUrl = json.optString("apkUrl", ""),
            changelog = "",
            forceUpdate = false,
            prerelease = false,
            sha256 = json.optString("sha256", "")
        )
    }

    /**
     * 读一次正式版档案并存进 ota prefs（离线兜底用；下次打开有网再刷新）。
     * 全部失败一律吞掉——读不到就用 prefs 里的旧值，再没有就走兜底通用句，
     * 不打扰用户。网络在 Dispatchers.IO。
     */
    suspend fun refreshFormalLatest(context: Context) {
        withContext(Dispatchers.IO) {
            val body = fetchManifestText(FORMAL_MANIFEST_URL) ?: return@withContext
            val info = parseFormalLatest(body) ?: return@withContext
            prefs(context).edit()
                .putInt(KEY_FORMAL_VERSION_CODE, info.versionCode)
                .putString(KEY_FORMAL_VERSION_NAME, info.versionName)
                .apply()
        }
    }

    /** prefs 里存的上次读到的正式版最新版本（没读到过返回 null） */
    fun formalLatest(context: Context): OtaInfo? {
        val p = prefs(context)
        val code = p.getInt(KEY_FORMAL_VERSION_CODE, 0)
        val name = p.getString(KEY_FORMAL_VERSION_NAME, "") ?: ""
        if (code <= 0 || name.isBlank()) return null
        return OtaInfo(
            versionCode = code,
            versionName = name,
            apkUrl = "",
            changelog = "",
            forceUpdate = false,
            prerelease = false,
            sha256 = ""
        )
    }

    /**
     * v0.68.80：是否加入测试计划，默认 false。开启后检查更新改读
     * 测试通道 update-test.json（外加正式通道取高者）；关闭后只读
     * 正式通道 update.json，并自动清掉当前展示的测试版
     * （TODAY 卡片行不残留）。
     */
    fun isBetaOptIn(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BETA_OPT_IN, false)

    fun setBetaOptIn(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_BETA_OPT_IN, value).apply()
        if (!value && latestAvailable.value?.prerelease == true) {
            latestAvailable.value = null
        }
    }

    fun markChecked(context: Context) {
        prefs(context).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    // v0.41.12：DownloadManager 已废弃，下载走 OtaDownloader（App 内 OkHttp）。
    // 旧方法 startDownload/downloadProgress/isDownloadComplete/sweepStaleDownloads
    // 及 KEY_DOWNLOAD_ID 已删除。

    /** 已下载好的 APK 文件（不存在或为空返回 null） */
    fun downloadedApk(context: Context): File? {
        val f = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), APK_FILE_NAME
        )
        return if (f.exists() && f.length() > 0) f else null
    }

    /** 已下载的包是否就是指定版本：防止"直接安装"命中旧包/残缺包 */
    fun isDownloadedVersion(context: Context, versionCode: Int): Boolean =
        isDownloadComplete(context, versionCode)

    /**
     * v0.65.6：下载是否真正完成——complete 标记 + 版本号对上 + 文件存在
     * + 长度与服务端 Content-Length 一致（已知时）。partial 文件一律不算。
     */
    fun isDownloadComplete(context: Context, versionCode: Int): Boolean {
        val p = prefs(context)
        if (!p.getBoolean(KEY_DOWNLOAD_COMPLETE, false)) return false
        if (p.getInt(KEY_TARGET_VERSION, 0) != versionCode) return false
        val f = downloadedApk(context) ?: return false
        val expected = p.getLong(KEY_EXPECTED_SIZE, -1L)
        if (expected > 0 && f.length() != expected) return false
        return true
    }

    /** 下载已完成、是比当前更新的版本、且还没弹过安装提示 → 应该弹安装 */
    fun shouldPromptInstall(context: Context): Boolean {
        val p = prefs(context)
        val target = p.getInt(KEY_TARGET_VERSION, 0)
        return !p.getBoolean(KEY_INSTALL_PROMPTED, false) &&
            target > BuildConfig.VERSION_CODE &&
            isDownloadComplete(context, target)
    }

    // v0.41.12：shouldPromptInstall(context, completedId) 与 isOurDownload 已删除
    //（DownloadManager 废弃，下载走 OtaDownloader）。

    fun markInstallPrompted(context: Context) {
        prefs(context).edit().putBoolean(KEY_INSTALL_PROMPTED, true).apply()
    }

    /**
     * v0.65.6：OkHttp 下载器用——标记开始下载某版本。complete 标记清掉，
     * 之前的包无论是否完整都不再视为可安装（防 partial 残留被误装）。
     */
    fun markDownloadStart(context: Context, versionCode: Int) {
        prefs(context).edit()
            .putInt(KEY_TARGET_VERSION, versionCode)
            .putBoolean(KEY_INSTALL_PROMPTED, false)
            .putBoolean(KEY_DOWNLOAD_COMPLETE, false)
            .putLong(KEY_EXPECTED_SIZE, -1L)
            .apply()
    }

    /** v0.65.6：记录服务端 Content-Length（>0 时），用于完整性校验 */
    fun markDownloadSize(context: Context, size: Long) {
        if (size > 0) prefs(context).edit().putLong(KEY_EXPECTED_SIZE, size).apply()
    }

    /**
     * v0.65.6：标记下载完成——只有下载器校验通过（长度一致 + APK 可解析）
     * 后才调用。之前版本此方法与 markDownloadStart 同效，complete 标记从未真正使用。
     */
    fun markDownloadComplete(context: Context, versionCode: Int) {
        prefs(context).edit()
            .putInt(KEY_TARGET_VERSION, versionCode)
            .putBoolean(KEY_DOWNLOAD_COMPLETE, true)
            .apply()
    }

    /**
     * isValidApk 与 apkVersionCode 共用：读下载包的 PackageInfo。
     * SDK 33+ 走 PackageInfoFlags.of(0)，低版走旧重载；文件不存在或为空返回 null。
     */
    private fun packageArchiveInfo(context: Context, file: File): PackageInfo? {
        if (!file.exists() || file.length() <= 0) return null
        return if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageArchiveInfo(
                file.absolutePath, PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }
    }

    /**
     * v0.65.6：APK 是否可解析（防截断/损坏包）。下载完成时在 IO 线程校验一次；
     * 调用方在安装前兜底复查。返回 false 说明包坏了，不要安装。
     */
    fun isValidApk(context: Context, file: File): Boolean {
        return try {
            packageArchiveInfo(context, file) != null
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 读下载包内的 versionCode（读不到/不可解析返回 null）。
     * 下载完成时与 manifest 声称的 versionCode 比对，防错包被当成功。
     */
    fun apkVersionCode(context: Context, file: File): Int? {
        return try {
            packageArchiveInfo(context, file)?.longVersionCode?.toInt()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * App 版本变化（升级/重装）后调用：清理旧安装包与旧下载状态，
     * 避免下次更新时"直接安装"命中旧包。建议在 MainActivity.onCreate 调用。
     * 版本变化时同时清掉 latestAvailable（它指的那个版本已经装上了，
     * 升级卡即消失；装上新版后下一次检查会重新判定）。
     */
    fun onAppUpgraded(context: Context) {
        val p = prefs(context)
        if (p.getInt(KEY_LAST_RUN_VERSION, 0) != BuildConfig.VERSION_CODE) {
            downloadedApk(context)?.delete()
            clearAvailable()
            p.edit()
                .putInt(KEY_LAST_RUN_VERSION, BuildConfig.VERSION_CODE)
                .putBoolean(KEY_INSTALL_PROMPTED, false)
                .putBoolean(KEY_DOWNLOAD_COMPLETE, false)
                .apply()
        }
    }

    /**
     * 弹安装：有"安装未知应用"权限走 FileProvider 安装，否则先引导去开权限。
     * v0.40.0：返回是否真的拉起了安装器——没权限只跳了设置页时返回 false，
     * 调用方此时不要 markInstallPrompted，用户开完权限回来 onResume 会再弹。
     */
    fun promptInstall(context: Context, apkFile: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            IslandToasts.show("要先去设置里打开「安装未知应用」，开完回来我会自动弹出安装")
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        return true
    }
}
