package com.bobot.ailauncher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** 用户自定义分组定义 */
data class CustomGroupDef(val id: String, val label: String)

/**
 * 用户整理分类：SharedPreferences "custom_cats"。
 * - "mapping": {packageName: groupId}，用户手动指定的应用归属（覆盖自动匹配）
 * - "groups": [{id, label}]，用户新建的自定义分组
 */
object CustomCategories {
    private const val PREFS = "custom_cats"

    /** mapping 变化通知：增删例外后 bump，程序坞 AI 页/长按菜单重算。 */
    val mappingTick = MutableStateFlow(0)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** packageName -> groupId */
    fun getMapping(context: Context): Map<String, String> {
        val out = mutableMapOf<String, String>()
        try {
            val obj = JSONObject(prefs(context).getString("mapping", "{}").orEmpty())
            obj.keys().forEach { k -> out[k] = obj.optString(k, "") }
        } catch (_: Exception) {
        }
        return out.filterValues { it.isNotBlank() }
    }

    /**
     * 写一条手动归属（AI 页增删例外用，见 AiApps）：[groupId] 为 null
     * 或空白时删除该包的记录。只写 mapping，不写 groups 定义——
     * 能力页对未知 groupId 直接忽略，零影响。
     */
    fun setMapping(context: Context, packageName: String, groupId: String?) {
        try {
            val obj = JSONObject(prefs(context).getString("mapping", "{}").orEmpty())
            if (groupId.isNullOrBlank()) obj.remove(packageName)
            else obj.put(packageName, groupId)
            prefs(context).edit().putString("mapping", obj.toString()).apply()
        } catch (_: Exception) {
        }
        mappingTick.value++
    }

    fun getCustomGroups(context: Context): List<CustomGroupDef> {
        val out = mutableListOf<CustomGroupDef>()
        try {
            val arr = JSONArray(prefs(context).getString("groups", "[]").orEmpty())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id", "")
                val label = o.optString("label", "")
                if (id.isNotBlank() && label.isNotBlank()) out += CustomGroupDef(id, label)
            }
        } catch (_: Exception) {
        }
        return out
    }

}
