package ai.elimu.soundcards.task

private val GIF_SIGNATURES = setOf("GIF87a", "GIF89a")

internal fun isGifHeader(header: ByteArray): Boolean {
    if (header.size < 6) {
        return false
    }
    return header.copyOfRange(0, 6).toString(Charsets.US_ASCII) in GIF_SIGNATURES
}
