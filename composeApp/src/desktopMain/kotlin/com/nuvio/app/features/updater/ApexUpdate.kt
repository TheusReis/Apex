package com.nuvio.app.features.updater

import java.io.File
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

internal object ApexUpdate {
    const val owner = "TheusReis"
    const val repo = "Apex"
    private const val publicKey = "MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAssYeypH/92iuMJPT5yBSe9fDXt1UG5oKBLEeyCc602hlY2ewVoult6S/HigkYWjQdg2ZLBWb3uLpBd4GaYgcHZSQM3yRKV74enstxnxs3mjhLkbSV+o0iV9NyoHuQpuBGiy2aVNZ5mB1zC3qJ8XYn7oSzfBW+jhje+Jki6RcZleHKpbJH0HNbuwq8ZRMOqjZ6kq7tVL1cl5gWkjabjhDfE2Ewytx5/seIYQ8oFeVXVO07SdySr/A8nYeH64WMFe2rGRzFIY9vYqLC/RVwjmFTWlSBDrfDPMeYhbAH0F/2+IY6XdLr41VkB/pYj3qm0Hi9UX2zyPl7cZdxmgQtGfm//SfXrtKgBn1Y9ScfZ9Qn6ipRYUMgZuuvoYpQA/ABaovy/t+Wp0xcqm+xOMmjhbxgMf52svX0gqS8Wpla9I+0+iMADNmTvL83Ffs0x4x7IfyD6klOAq2YkVwwf+a0TQ475Kb/+iUtQzl0GnuHuOqhm5v71Q2Ypk7Tx+CcOimNFURAgMBAAE="
    private val key by lazy {
        KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)))
    }

    fun url(name: String, current: String): String {
        val version = name.removePrefix("Apex-Windows-x64-").removeSuffix(".msi")
        require(name == "Apex-Windows-x64-$version.msi" && VersionUtils.isRemoteNewer(version, current))
        return "https://github.com/$owner/$repo/releases/download/v$version/$name"
    }

    // Bind the file name (including the version) and every MSI byte to the release signature.
    fun verify(file: File, name: String, signature: ByteArray, signer: PublicKey = key): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(signer)
        verifier.update((name + "\n").toByteArray())
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val size = input.read(buffer)
                if (size < 0) break
                verifier.update(buffer, 0, size)
                digest.update(buffer, 0, size)
            }
        }
        check(verifier.verify(signature)) { "A assinatura da atualização do Apex é inválida." }
        return java.util.HexFormat.of().formatHex(digest.digest())
    }
}
