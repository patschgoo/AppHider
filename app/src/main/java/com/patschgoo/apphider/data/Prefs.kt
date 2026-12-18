package com.patschgoo.apphider.data

import android.content.Context

/** Small persistent store for the user's protected list and the apps we hid. */
class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences("apphider", Context.MODE_PRIVATE)

    /** Packages the user added to the "don't touch" list. */
    var userProtected: Set<String>
        get() = prefs.getStringSet(KEY_PROTECTED, emptySet())!!.toSet()
        set(value) = prefs.edit().putStringSet(KEY_PROTECTED, value).apply()

    /** Packages that AppHider hid, so "Restore all" can bring them back. */
    var hiddenByUs: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN, emptySet())!!.toSet()
        set(value) = prefs.edit().putStringSet(KEY_HIDDEN, value).apply()

    var guideDismissed: Boolean
        get() = prefs.getBoolean(KEY_GUIDE_DISMISSED, false)
        set(value) = prefs.edit().putBoolean(KEY_GUIDE_DISMISSED, value).apply()

    private companion object {
        const val KEY_PROTECTED = "user_protected"
        const val KEY_HIDDEN = "hidden_by_us"
        const val KEY_GUIDE_DISMISSED = "guide_dismissed"
    }
}
