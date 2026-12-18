package com.patschgoo.apphider.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.patschgoo.apphider.BuildConfig
import com.patschgoo.apphider.IShellService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    /** The Shizuku app is not installed. */
    NOT_INSTALLED,

    /** Shizuku is installed but its service is not running (e.g. after a reboot). */
    NOT_RUNNING,

    /** Shizuku is running but too old for this app. */
    OUTDATED,

    /** Shizuku is running and we have not asked for permission yet. */
    PERMISSION_NEEDED,

    /** The user denied permission and chose not to be asked again. */
    PERMISSION_DENIED,

    /** Everything is ready. */
    READY,
}

data class CommandResult(val exitCode: Int, val output: String) {
    val isSuccess get() = exitCode == 0
}

/**
 * Tracks Shizuku's state and runs privileged shell commands through a
 * Shizuku user service.
 */
class ShizukuManager(private val context: Context) {

    private val _status = MutableStateFlow(ShizukuStatus.NOT_RUNNING)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val service = MutableStateFlow<IShellService?>(null)
    private var bound = false

    private val serviceArgs = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, ShellService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("shell")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                service.value = IShellService.Stub.asInterface(binder)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service.value = null
            bound = false
        }
    }

    private val binderReceived = Shizuku.OnBinderReceivedListener { refresh() }
    private val binderDead = Shizuku.OnBinderDeadListener {
        service.value = null
        bound = false
        refresh()
    }
    private val permissionResult =
        Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }

    fun start() {
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permissionResult)
        refresh()
    }

    /** Re-reads Shizuku's state, and binds the shell service once ready. */
    fun refresh() {
        val newStatus = computeStatus()
        _status.value = newStatus
        if (newStatus == ShizukuStatus.READY) bindService()
    }

    fun requestPermission() {
        if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        }
    }

    /** True when Shizuku runs as root rather than as the adb shell user. */
    fun isRoot(): Boolean = runCatching { Shizuku.getUid() == 0 }.getOrDefault(false)

    suspend fun exec(vararg command: String): CommandResult {
        val shell = try {
            withTimeout(SERVICE_TIMEOUT_MS) {
                bindService()
                service.filterNotNull().first()
            }
        } catch (e: Exception) {
            return CommandResult(-1, "Could not reach Shizuku. Is it still running? ($e)")
        }
        return withContext(Dispatchers.IO) {
            try {
                val raw = shell.exec(arrayOf(*command))
                val code = raw.substringBefore('\n').trim().toIntOrNull() ?: -1
                CommandResult(code, raw.substringAfter('\n', "").trim())
            } catch (e: Exception) {
                service.value = null
                bound = false
                CommandResult(-1, "Shizuku connection lost ($e)")
            }
        }
    }

    private fun bindService() {
        if (bound || service.value != null) return
        if (computeStatus() != ShizukuStatus.READY) return
        try {
            Shizuku.bindUserService(serviceArgs, connection)
            bound = true
        } catch (e: Exception) {
            bound = false
        }
    }

    private fun computeStatus(): ShizukuStatus {
        if (!Shizuku.pingBinder()) {
            return if (isShizukuInstalled()) ShizukuStatus.NOT_RUNNING
            else ShizukuStatus.NOT_INSTALLED
        }
        if (Shizuku.isPreV11()) return ShizukuStatus.OUTDATED
        return when {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                ShizukuStatus.READY
            Shizuku.shouldShowRequestPermissionRationale() ->
                ShizukuStatus.PERMISSION_DENIED
            else -> ShizukuStatus.PERMISSION_NEEDED
        }
    }

    private fun isShizukuInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val PERMISSION_REQUEST_CODE = 1001
        private const val SERVICE_TIMEOUT_MS = 15_000L
    }
}
