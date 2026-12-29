package com.nuvio.app.features.updater

import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

internal object WindowsUpdateRestart {
    // Run outside the installed runtime so Windows Installer can replace its files.
    // Keep all paths out of the command text, including paths with spaces and quotes.
    fun prepare(msi: File, digest: String) {
        val launcher = File(checkNotNull(System.getProperty("jpackage.app-path"))).canonicalFile
        check(launcher.isFile && launcher.name.equals("Apex.exe", ignoreCase = true))
        val system = File(checkNotNull(System.getenv("SystemRoot")), "System32")
        val shell = File(system, "WindowsPowerShell/v1.0/powershell.exe")
        val process = ProcessBuilder(
            shell.absolutePath, "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
            "-Command", script(),
        ).apply {
            directory(system)
            environment().apply {
                put("APEX_PARENT_ID", ProcessHandle.current().pid().toString())
                put("APEX_PACKAGE", msi.absolutePath)
                put("APEX_DIGEST", digest)
                put("APEX_LAUNCHER", launcher.absolutePath)
            }
            redirectError(ProcessBuilder.Redirect.DISCARD)
        }.start()
        try {
            val ready = CompletableFuture.supplyAsync { process.inputStream.bufferedReader().readLine() }
            check(ready.get(30, TimeUnit.SECONDS) == "READY" && process.isAlive)
        } catch (failure: Exception) {
            process.destroyForcibly()
            throw failure
        }
    }

    internal fun script(): String =
        checkNotNull(javaClass.getResourceAsStream("/apex-update.ps1")).bufferedReader().use { it.readText() }
}
