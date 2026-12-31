package com.bobot.ailauncher.data

import com.bobot.ailauncher.ui.settings.betaPlanHint
import com.bobot.ailauncher.ui.settings.isVersionUpdateRowClickable
import com.bobot.ailauncher.ui.settings.versionUpdateHint
import com.bobot.ailauncher.ui.settings.versionUpdateTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 版本卡合并单测（2026-11-14 Bob 定：检查更新 + 加入测试计划合成一张卡，
 * 两行、中间一条细分隔线）。仓库没有 Compose UI 测试 harness，这里锁死
 * 驱动上行文案与点按的纯函数；行结构（上行点按只走更新、下行开关只走
 * 测试计划、下载中开关照常用）靠代码结构 + 真机验收。
 * 文案与原来检查更新卡逐字一致——合并只改排布，不改说法。
 */
class VersionCardTest {

    // 主文六态

    @Test
    fun `idle title is check update`() {
        assertEquals(
            "检查更新",
            versionUpdateTitle(
                checking = false, downloading = false,
                downloadDone = false, downloadFailed = false,
                updateVersionName = null
            )
        )
    }

    @Test
    fun `checking title`() {
        assertEquals(
            "正在帮你检查…",
            versionUpdateTitle(
                checking = true, downloading = false,
                downloadDone = false, downloadFailed = false,
                updateVersionName = null
            )
        )
    }

    @Test
    fun `downloading title carries version`() {
        assertEquals(
            "正在下载 v1.3.54",
            versionUpdateTitle(
                checking = false, downloading = true,
                downloadDone = false, downloadFailed = false,
                updateVersionName = "1.3.54"
            )
        )
    }

    @Test
    fun `downloaded title`() {
        assertEquals(
            "已经下载好了",
            versionUpdateTitle(
                checking = false, downloading = false,
                downloadDone = true, downloadFailed = false,
                updateVersionName = "1.3.54"
            )
        )
    }

    @Test
    fun `failed title`() {
        assertEquals(
            "这次没下载下来",
            versionUpdateTitle(
                checking = false, downloading = false,
                downloadDone = false, downloadFailed = true,
                updateVersionName = "1.3.54"
            )
        )
    }

    @Test
    fun `update available title carries version`() {
        assertEquals(
            "有新版本 v1.3.54，可以更新了",
            versionUpdateTitle(
                checking = false, downloading = false,
                downloadDone = false, downloadFailed = false,
                updateVersionName = "1.3.54"
            )
        )
    }

    // 副文四态（下载中除外）

    @Test
    fun `idle hint is current version`() {
        assertEquals(
            "当前版本 v1.3.53",
            versionUpdateHint(
                downloading = false, downloadDone = false, downloadFailed = false,
                updateVersionName = null, changelog = null,
                currentVersionName = "1.3.53"
            )
        )
    }

    @Test
    fun `downloaded hint is null install button instead`() {
        assertNull(
            versionUpdateHint(
                downloading = false, downloadDone = true, downloadFailed = false,
                updateVersionName = "1.3.54", changelog = "修复若干问题",
                currentVersionName = "1.3.53"
            )
        )
    }

    @Test
    fun `failed hint is null retry button instead`() {
        assertNull(
            versionUpdateHint(
                downloading = false, downloadDone = false, downloadFailed = true,
                updateVersionName = "1.3.54", changelog = "修复若干问题",
                currentVersionName = "1.3.53"
            )
        )
    }

    @Test
    fun `update available hint is changelog`() {
        assertEquals(
            "修复若干问题",
            versionUpdateHint(
                downloading = false, downloadDone = false, downloadFailed = false,
                updateVersionName = "1.3.54", changelog = "修复若干问题",
                currentVersionName = "1.3.53"
            )
        )
    }

    @Test
    fun `downloading hint is null progress bar instead`() {
        assertNull(
            versionUpdateHint(
                downloading = true, downloadDone = false, downloadFailed = false,
                updateVersionName = "1.3.54", changelog = "修复若干问题",
                currentVersionName = "1.3.53"
            )
        )
    }

    // 点按：检查中 / 下载中无反应，其余各态都有动作

    @Test
    fun `row not clickable while checking or downloading`() {
        assertFalse(isVersionUpdateRowClickable(checking = true, downloading = false))
        assertFalse(isVersionUpdateRowClickable(checking = false, downloading = true))
    }

    @Test
    fun `row clickable when idle`() {
        assertTrue(isVersionUpdateRowClickable(checking = false, downloading = false))
    }

    // 下行副文（2026-11-14 Bob 定：不要一句写死——随开关状态变，
    // 告诉用户升级会升到什么版本）。五种情况逐字锁死；比较用
    // versionCode，versionName 只做展示。

    private fun info(code: Int, name: String, prerelease: Boolean = true) = OtaInfo(
        versionCode = code, versionName = name,
        apkUrl = "https://example.com/app.apk", changelog = "",
        prerelease = prerelease
    )

    @Test
    fun `beta on with newer test version names it`() {
        assertEquals(
            "开着，下次升级会升到测试版 v1.3.57",
            betaPlanHint(
                betaOptIn = true,
                latestTestVersion = info(514, "1.3.57"),
                latestFormalVersion = info(446, "1.1.0", prerelease = false),
                currentVersionCode = 513
            )
        )
    }

    @Test
    fun `beta on already latest test version`() {
        assertEquals(
            "开着，已经是最新测试版了",
            betaPlanHint(
                betaOptIn = true,
                latestTestVersion = info(514, "1.3.57"),
                latestFormalVersion = info(446, "1.1.0", prerelease = false),
                currentVersionCode = 514
            )
        )
    }

    @Test
    fun `beta on with newer formal version names it formal`() {
        // 双通道取高者：正式版比最新测试版新时，副文如实说正式版
        assertEquals(
            "开着，下次升级会升到正式版 v1.5.0",
            betaPlanHint(
                betaOptIn = true,
                latestTestVersion = info(697, "1.5.0", prerelease = false),
                latestFormalVersion = info(697, "1.5.0", prerelease = false),
                currentVersionCode = 690
            )
        )
    }

    @Test
    fun `beta off with newer formal version names it`() {
        assertEquals(
            "关着，下次升级只会升到正式版 v1.1.0",
            betaPlanHint(
                betaOptIn = false,
                latestTestVersion = info(514, "1.3.57"),
                latestFormalVersion = info(446, "1.1.0", prerelease = false),
                currentVersionCode = 400
            )
        )
    }

    @Test
    fun `beta off already latest formal version`() {
        assertEquals(
            "关着，已经是最新正式版了",
            betaPlanHint(
                betaOptIn = false,
                latestTestVersion = info(514, "1.3.57"),
                latestFormalVersion = info(446, "1.1.0", prerelease = false),
                currentVersionCode = 513
            )
        )
    }

    @Test
    fun `unknown version falls back to generic sentence`() {
        // 开着但测试轨道版本号未知 → 兜底（正式轨道版本号再全也不用）
        assertEquals(
            "开着收测试版，关掉只收正式版",
            betaPlanHint(
                betaOptIn = true,
                latestTestVersion = null,
                latestFormalVersion = info(446, "1.1.0", prerelease = false),
                currentVersionCode = 513
            )
        )
        // 关着但正式轨道版本号未知 → 兜底（测试轨道版本号再全也不用）
        assertEquals(
            "开着收测试版，关掉只收正式版",
            betaPlanHint(
                betaOptIn = false,
                latestTestVersion = info(514, "1.3.57"),
                latestFormalVersion = null,
                currentVersionCode = 513
            )
        )
    }
}
