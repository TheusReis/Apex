package com.nuvio.app.features.updater

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.nuvio.app.core.storage.DesktopStorage
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtonStyle
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.NuvioTheme
import com.sun.jna.Native
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private interface InstallerApi : StdCallLibrary {
    fun MsiEnumRelatedProductsW(upgrade: WString, reserved: Int, index: Int, product: CharArray): Int
    fun MsiGetProductInfoExW(product: WString, sid: WString?, context: Int, property: WString,
                             value: CharArray, length: IntByReference): Int
}

internal object ApexMigration {
    private val installer by lazy { Native.load("msi", InstallerApi::class.java) }
    private val perUser = WString("{EC501A08-10A6-4A7D-9695-86B4F3A5AD51}")
    private val sharedUpgrade = WString("{395990EE-9B8A-3548-922C-E7A23A495B8D}")
    private const val USER = 2
    private const val MACHINE = 4

    private fun property(code: String, context: Int, key: String): String? {
        val buffer = CharArray(32768)
        val result = installer.MsiGetProductInfoExW(WString(code), null, context, WString(key),
            buffer, IntByReference(buffer.size))
        return if (result == 0) Native.toString(buffer) else null
    }

    internal fun machineProduct(launcher: File): String? {
        val current = launcher.canonicalFile
        if (!current.isFile || !current.name.equals("Apex.exe", true)) return null
        val installedForUser = products(perUser).any { id ->
            val local = property(id, USER, "InstallLocation")
            !local.isNullOrBlank() && File(local, "Apex.exe").canonicalFile == current
        }
        if (!installedForUser) return null
        for (id in products(sharedUpgrade)) {
            val shared = property(id, MACHINE, "InstallLocation")
            if (shared.isNullOrBlank() || property(id, MACHINE, "InstalledProductName") != "Apex") continue
            val old = File(shared, "Apex.exe").canonicalFile
            val version = property(id, MACHINE, "VersionString")?.removePrefix("1.1.")?.toIntOrNull()
            if (version != null && version in 1..68 && old.isFile && old != current) return id
        }
        return null
    }

    private fun products(upgrade: WString): List<String> = buildList {
        val code = CharArray(39)
        var index = 0
        while (installer.MsiEnumRelatedProductsW(upgrade, 0, index++, code) == 0) add(Native.toString(code))
    }

    fun find(): String? = System.getProperty("jpackage.app-path")?.let { machineProduct(File(it)) }

    fun remove(product: String): Boolean {
        if (find() != product) return false
        val engine = File(System.getenv("SystemRoot"), "System32/msiexec.exe")
        val shell = File(engine.parentFile, "WindowsPowerShell/v1.0/powershell.exe")
        val child = ProcessBuilder(shell.absolutePath, "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
            "-Command", "\$ErrorActionPreference = 'Stop'; exit (Start-Process -FilePath ([Environment]::SystemDirectory + '\\msiexec.exe') " +
                "-ArgumentList @('/x', \$env:APEX_OLD_PRODUCT, '/passive', '/norestart') -Verb RunAs -Wait -PassThru).ExitCode")
        child.environment()["APEX_OLD_PRODUCT"] = product
        val result = child.start().waitFor()
        return result in listOf(0, 3010) && property(product, MACHINE, "InstallLocation") == null
    }
}

@Composable
internal fun ApexMigrationPrompt() {
    val scope = rememberCoroutineScope()
    val store = remember { DesktopStorage.store("nuvio_updater") }
    var legacy by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val found = withContext(Dispatchers.IO) { runCatching { ApexMigration.find() }.getOrNull() }
        if (found != store.getString("kept_machine_install")) legacy = found
    }
    val product = legacy ?: return
    NuvioTheme(darkTheme = true) {
        DialogSurface(onDismissRequest = { if (!busy) legacy = null }, title = "Duas instalações do Apex") {
            Text("Você já está usando o Apex do seu perfil. Remover a versão antiga evita atalhos duplicados e mantém seus dados. As outras contas deste PC perderão o acesso à versão compartilhada. O Windows pode pedir autorização.")
            if (failed) Text("A versão antiga não foi removida. Você pode tentar novamente.")
            DialogButtons {
                DialogButton("Manter as duas", {
                    store.putString("kept_machine_install", product)
                    legacy = null
                }, enabled = !busy)
                DialogButton("Remover versão antiga", {
                    busy = true
                    scope.launch {
                        val removed = withContext(Dispatchers.IO) { runCatching { ApexMigration.remove(product) }.getOrDefault(false) }
                        busy = false
                        failed = !removed
                        if (removed) legacy = null
                    }
                }, style = DialogButtonStyle.Destructive, enabled = !busy, loading = busy)
            }
        }
    }
}
