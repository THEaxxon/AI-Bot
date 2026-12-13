package com.axxon.linguabot

import android.content.Context

/** Settings saved on the phone only. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("linguabot", Context.MODE_PRIVATE)

    init {
        // Version 1 used the slower "Flash" model for everyone: switch once to the fast one.
        if (!sp.getBoolean("modelV2", false)) {
            sp.edit().putString("model", FAST_MODEL).putBoolean("modelV2", true).apply()
        }
    }

    var apiKey: String
        get() = sp.getString("apiKey", "") ?: ""
        set(v) = sp.edit().putString("apiKey", v.trim()).apply()

    var model: String
        get() = sp.getString("model", FAST_MODEL) ?: FAST_MODEL
        set(v) = sp.edit().putString("model", v).apply()

    var pairId: String
        get() = sp.getString("pair", LANG_PAIRS.first().id) ?: LANG_PAIRS.first().id
        set(v) = sp.edit().putString("pair", v).apply()

    var micTarget: Boolean
        get() = sp.getBoolean("micTarget", false)
        set(v) = sp.edit().putBoolean("micTarget", v).apply()

    /** "system", "light" or "dark". */
    var theme: String
        get() = sp.getString("theme", "system") ?: "system"
        set(v) = sp.edit().putString("theme", v).apply()

    companion object {
        // Google's aliases that always point to the newest model of each kind.
        const val FAST_MODEL = "gemini-flash-lite-latest"
        const val SMART_MODEL = "gemini-flash-latest"
    }
}
