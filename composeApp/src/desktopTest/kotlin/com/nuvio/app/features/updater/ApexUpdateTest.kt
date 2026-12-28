package com.nuvio.app.features.updater

import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.Signature
import kotlin.test.*

class ApexUpdateTest {
    private val name = "Apex-Windows-x64-0.1.55-alpha.msi"
    private val current = "0.1.54-alpha"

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
            ApexUpdate.verify(file, name, signature, keys.public)
            assertFails { ApexUpdate.verify(file, name.replace("55","56"), signature, keys.public) }
            file.appendText("changed")
            assertFails { ApexUpdate.verify(file, name, signature, keys.public) }
        } finally {
            file.delete()
        }
    }
}
