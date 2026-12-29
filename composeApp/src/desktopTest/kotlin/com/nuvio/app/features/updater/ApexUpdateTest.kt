package com.nuvio.app.features.updater

import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.Signature
import kotlin.test.*

class ApexUpdateTest {
    private val name = "Apex-Windows-x64-0.1.55-alpha.msi"
    private val current = "0.1.54-alpha"

    @Test fun migrationRequiresARegisteredPerUserLauncher() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val temp = Files.createTempDirectory("apex-launcher-test").toFile()
        val launcher = temp.resolve("Apex.exe")
        try {
            launcher.createNewFile()
            assertNull(ApexMigration.machineProduct(launcher))
        } finally {
            launcher.delete()
            temp.delete()
        }
    }

    @Test fun acceptsOnlyNewerWindowsReleases() {
        assertEquals("https://github.com/TheusReis/Apex/releases/download/v0.1.55-alpha/$name", ApexUpdate.url(name, current))
        for (invalid in listOf(name.replace("55", "54"), name.replace("55", "53"), "../$name", "$name.exe", name.replace("x64", "arm64"))) {
            assertFails { ApexUpdate.url(invalid, current) }
        }
    }

    @Test fun onlyCompleteSignedReleasePairsAreOffered() {
        val response = """[
          {"tag_name":"v0.1.56-alpha","assets":[{"name":"Apex-Windows-x64-0.1.56-alpha.msi","browser_download_url":"missingSignature"}]},
          {"tag_name":"v0.1.55-alpha","prerelease":true,"assets":[
            {"name":"$name.sig","browser_download_url":"sig"},
            {"name":"$name","browser_download_url":"msi"}]}
        ]"""
        val update = AppUpdaterRepository.selectUpdate(response, UpdateChannel.ALL_RELEASES, emptyList(), AppUpdateAssetSelector(listOf(".msi")))
        assertEquals(name, update?.assetName)
    }

    @Test fun restartHelperChecksThePackageAndWaitsForExit() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val file = Files.createTempFile("Apex João & test ", ".msi").toFile()
        try {
            file.writeText("test")
            val digest = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08"
            val shell = java.io.File(System.getenv("SystemRoot"), "System32/WindowsPowerShell/v1.0/powershell.exe")
            fun simulate(hash: String): String {
                // Stub both process launches. The test never runs Windows Installer or closes the app.
                val script = """
                    function Start-Process {
                        param([string]${'$'}FilePath, [string]${'$'}ArgumentList, [string]${'$'}WindowStyle, [switch]${'$'}Wait,
                            [switch]${'$'}PassThru, [string]${'$'}WorkingDirectory)
                        [Console]::WriteLine(${'$'}FilePath + '|' + ${'$'}ArgumentList)
                        if (${'$'}PassThru) { return @{ ExitCode = 0 } }
                    }
                """.trimIndent() + "\n" + WindowsUpdateRestart.script()
                    .replace("!${'$'}parent.WaitForExit(60000)", "0")
                val child = ProcessBuilder(shell.absolutePath, "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
                    "-Command", script).apply {
                    environment().putAll(mapOf("APEX_PARENT_ID" to ProcessHandle.current().pid().toString(),
                        "APEX_PACKAGE" to file.absolutePath, "APEX_DIGEST" to hash, "APEX_LAUNCHER" to file.absolutePath))
                }.start()
                assertTrue(child.waitFor(20, java.util.concurrent.TimeUnit.SECONDS))
                return child.inputStream.bufferedReader().readText()
            }
            assertTrue(WindowsUpdateRestart.script().contains("WaitForExit(60000)"))
            assertEquals("", simulate("invalid"))
            val calls = simulate(digest).lines().filter(String::isNotEmpty)
            assertEquals("READY", calls.first())
            assertTrue(calls[1].contains("msiexec.exe|/i ") && calls[1].endsWith(" /qn /norestart"))
            assertTrue(calls[2].endsWith(".msi|"))
        } finally {
            file.delete()
        }
    }
    @Test fun signatureCoversVersionAndContents() {
        val file = Files.createTempFile("apex-test", ".msi").toFile()
        try {
            file.writeText("test")
            val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
            val signature = Signature.getInstance("SHA256withRSA").run {
                initSign(keys.private)
                update(("$name\n").toByteArray())
                update(file.readBytes())
                sign()
            }
            val digest = ApexUpdate.verify(file, name, signature, keys.public)
            assertEquals("9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08", digest)
            assertFails { ApexUpdate.verify(file, name.replace("55","56"), signature, keys.public) }
            file.appendText("changed")
            assertFails { ApexUpdate.verify(file, name, signature, keys.public) }
        } finally {
            file.delete()
        }
    }
}
