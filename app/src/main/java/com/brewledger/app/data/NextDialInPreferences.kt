package com.brewledger.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class NextDialInPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("brewlog_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private fun keyFor(beanId: Long, mode: BrewMode): String = "next_dial_in_${beanId}_${mode.name}"

    fun getTip(beanId: Long?, mode: BrewMode): NextDialInTip? {
        if (beanId == null || beanId <= 0L) return null
        val raw = prefs.getString(keyFor(beanId, mode), null) ?: return null
        return runCatching { json.decodeFromString<NextDialInTip>(raw) }.getOrNull()
    }

    fun saveTip(tip: NextDialInTip) {
        if (tip.beanId <= 0L) return
        val mode = BrewMode.fromNameOrDefault(tip.brewMode)
        prefs.edit().putString(keyFor(tip.beanId, mode), json.encodeToString(tip)).apply()
    }

    fun clearTip(beanId: Long?, mode: BrewMode) {
        if (beanId == null || beanId <= 0L) return
        prefs.edit().remove(keyFor(beanId, mode)).apply()
    }

    fun getAllTips(): List<NextDialInTip> {
        return prefs.all.entries
            .filter { it.key.startsWith("next_dial_in_") }
            .mapNotNull { (_, value) ->
                (value as? String)?.let { raw ->
                    runCatching { json.decodeFromString<NextDialInTip>(raw) }.getOrNull()
                }
            }
    }

    fun clearAllTips() {
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith("next_dial_in_") }
            .forEach { editor.remove(it) }
        editor.apply()
    }
}
