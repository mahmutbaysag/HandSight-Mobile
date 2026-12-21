package com.mahmutbaysag.handsightapp.vision

import android.content.Context
import org.json.JSONArray

data class FindingInfo(
    val id: String,
    val displayName: String,
    val severity: String,
    val departments: List<String>,
    val description: String,
    val lowDataWarning: Boolean,
    val enabled: Boolean
)

class FindingsRepository(context: Context) {

    private val findingsMap: Map<String, FindingInfo>

    init {
        val jsonText = context.assets.open("findings.json")
            .bufferedReader()
            .use { it.readText() }

        val array = JSONArray(jsonText)
        val map = mutableMapOf<String, FindingInfo>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val deptArr = obj.optJSONArray("departments")
            val depts = mutableListOf<String>()
            if (deptArr != null) {
                for (j in 0 until deptArr.length()) {
                    depts.add(deptArr.getString(j))
                }
            }
            val info = FindingInfo(
                id = obj.getString("id"),
                displayName = obj.getString("displayName"),
                severity = obj.getString("severity"),
                departments = depts,
                description = obj.getString("description"),
                lowDataWarning = obj.optBoolean("lowDataWarning", false),
                enabled = obj.optBoolean("enabled", true)
            )
            map[info.id] = info
        }
        findingsMap = map
    }

    fun getFinding(id: String): FindingInfo? {
        val item = findingsMap[id]
        return if (item != null && item.enabled) item else null
    }
}
