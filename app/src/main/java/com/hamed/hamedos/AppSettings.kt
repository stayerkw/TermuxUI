package com.hamed.hamedos

import android.content.Context
import com.hamed.hamedos.runtime.RuntimeKind

enum class AppLanguage(val tag: String) { AR("ar"), EN("en") }

/** Small key/value settings stored in the app's private SharedPreferences. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("hamedos_settings", Context.MODE_PRIVATE)

    var language: AppLanguage
        get() = AppLanguage.entries.firstOrNull { it.tag == prefs.getString(KEY_LANGUAGE, null) }
            ?: AppLanguage.AR // Arabic first
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value.tag).apply()

    var engine: RuntimeKind
        get() = RuntimeKind.entries.firstOrNull { it.name == prefs.getString(KEY_ENGINE, null) }
            ?: RuntimeKind.DEBIAN_PROOT
        set(value) = prefs.edit().putString(KEY_ENGINE, value.name).apply()

    /** Open the Linux desktop right after Linux starts (desktop-first). */
    var desktopOnStart: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_ON_START, true)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_ON_START, value).apply()

    private companion object {
        const val KEY_DESKTOP_ON_START = "desktop_on_start"

        const val KEY_LANGUAGE = "language"
        const val KEY_ENGINE = "engine_v2" // v2: Debian became the default
    }
}
