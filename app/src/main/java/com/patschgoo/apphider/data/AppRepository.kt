package com.patschgoo.apphider.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import com.patschgoo.apphider.shizuku.CommandResult
import com.patschgoo.apphider.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val isHidden: Boolean,
    /** Why the app is protected, or null when it can be hidden. */
    val protectedReason: String?,
    val isUserProtected: Boolean,
) {
    val isProtected get() = protectedReason != null
}

class AppRepository(
    private val context: Context,
    private val shizuku: ShizukuManager,
    private val prefs: Prefs,
) {
    private val pm: PackageManager = context.packageManager

    /** Android user id this app runs as (0 for the main user). */
    private val userId: Int = Process.myUid() / 100_000

    suspend fun loadApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val builtIn = ProtectedApps.builtIn(context)
        val userProtected = prefs.userProtected

        @Suppress("DEPRECATION")
        val apps = pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS)

        apps.map { info ->
            val pkg = info.packageName
            val reason = builtIn[pkg]
                ?: if (pkg in userProtected) "On your don't-touch list" else null
            AppEntry(
                packageName = pkg,
                label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg),
                isSystem = info.flags and
                    (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
                isHidden = isDisabled(pkg),
                protectedReason = reason,
                isUserProtected = pkg in userProtected && pkg !in builtIn,
            )
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    private fun isDisabled(pkg: String): Boolean = try {
        when (pm.getApplicationEnabledSetting(pkg)) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER -> true
            else -> false
        }
    } catch (e: IllegalArgumentException) {
        false
    }

    /**
     * Hides (disables for the current user) or shows (re-enables) an app.
     * Equivalent to `pm disable-user --user 0 <pkg>` / `pm enable --user 0 <pkg>`.
     */
    suspend fun setHidden(pkg: String, hidden: Boolean): CommandResult {
        if (hidden) {
            val reason = ProtectedApps.builtIn(context)[pkg]
                ?: if (pkg in prefs.userProtected) "On your don't-touch list" else null
            if (reason != null) return CommandResult(-1, "Protected: $reason")
        }

        val action = if (hidden) "disable-user" else "enable"
        val result = shizuku.exec("/system/bin/pm", action, "--user", userId.toString(), pkg)

        val nowHidden = withContext(Dispatchers.IO) { isDisabled(pkg) }
        if (nowHidden != hidden) {
            val detail = result.output.ifBlank { "exit code ${result.exitCode}" }
            return CommandResult(if (result.exitCode == 0) -1 else result.exitCode, detail)
        }

        prefs.hiddenByUs = if (hidden) prefs.hiddenByUs + pkg else prefs.hiddenByUs - pkg
        return CommandResult(0, result.output)
    }

    fun setUserProtected(pkg: String, protect: Boolean) {
        prefs.userProtected = if (protect) prefs.userProtected + pkg else prefs.userProtected - pkg
    }

    fun hiddenByUs(): Set<String> = prefs.hiddenByUs
}
