package com.patschgoo.apphider;

// Runs inside a process that Shizuku starts with shell (adb) or root rights.
interface IShellService {
    // Reserved transaction code that Shizuku calls to stop the service.
    void destroy() = 16777114;

    // Runs a command without a shell. Returns "<exit code>\n<combined output>".
    String exec(in String[] command) = 1;
}
