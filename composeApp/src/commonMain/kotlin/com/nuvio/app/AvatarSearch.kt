package com.nuvio.app

private val animated = mapOf(
    "1f60e" to "óculos sol cool", "1f47b" to "fantasma terror", "1f63b" to "gato amor",
    "1f525" to "fogo", "1f480" to "caveira terror", "1f602" to "riso rir alegria",
    "1f47d" to "alien espaço", "1f916" to "robô", "1f60d" to "amor coração",
    "1f608" to "diabo roxo", "1f631" to "medo susto", "1f62d" to "choro triste",
)
private val commonsFile = Regex("""[a-f0-9]/[a-f0-9]{2}/[^/\\?#\s]{1,320}\.(?:jpg|jpeg|png|gif)""", RegexOption.IGNORE_CASE)
private const val commons = "https://upload.wikimedia.org/wikipedia/commons/"

// Profile preferences are untrusted. Never pass arbitrary URLs to the image loader.
internal fun externalAvatarUrl(ref: String): String? {
    if (ref.startsWith("noto:")) {
        val code = ref.substringAfter(':')
        return if (code in animated) "https://fonts.gstatic.com/s/e/notoemoji/latest/$code/512.gif" else null
    }
    if (!ref.startsWith("commons:")) return null
    val path = ref.substringAfter(':')
    if (!commonsFile.matches(path) || Regex("%(?:2f|5c|00)", RegexOption.IGNORE_CASE).containsMatchIn(path)) return null
    return if (path.endsWith(".gif", true)) commons + path
        else "${commons}thumb/$path/250px-${path.substringAfterLast('/')}"
}
