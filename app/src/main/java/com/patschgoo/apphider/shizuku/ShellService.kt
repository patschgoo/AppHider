package com.patschgoo.apphider.shizuku

import com.patschgoo.apphider.IShellService
import kotlin.system.exitProcess

/**
 * Shizuku user service. Shizuku instantiates this class by name in its own
 * process, which runs as the shell user (uid 2000) or as root, so the
 * commands it runs have the same rights as `adb shell`.
 */
class ShellService : IShellService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(command: Array<String>): String {
        return try {
            val process = ProcessBuilder(*command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            "$exitCode\n$output"
        } catch (e: Exception) {
            "-1\n$e"
        }
    }
}
