package com.axxon.linguabot

import android.content.Context

/** Settings saved on the phone only (never uploaded anywhere except the key, sent to Google with each question). */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("linguabot", Context.MODE_PRIVATE)

    var apiKey: String
        get() = sp.getString("apiKey", "") ?: ""
        set(v) = sp.edit().putString("apiKey", v.trim()).apply()

    var model: String
        get() = sp.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(v) = sp.edit().putString("model", v.trim().ifEmpty { DEFAULT_MODEL }).apply()

    var pairId: String
        get() = sp.getString("pair", LANG_PAIRS.first().id) ?: LANG_PAIRS.first().id
        set(v) = sp.edit().putString("pair", v).apply()

    var micTarget: Boolean
        get() = sp.getBoolean("micTarget", false)
        set(v) = sp.edit().putBoolean("micTarget", v).apply()

    companion object {
        // Google's alias that always points to its newest "Flash" model.
        const val DEFAULT_MODEL = "gemini-flash-latest"
    }
}
