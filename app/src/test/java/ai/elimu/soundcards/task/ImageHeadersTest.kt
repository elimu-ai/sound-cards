package ai.elimu.soundcards.task

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageHeadersTest {
    @Test
    fun recognizesBothGifSignatures() {
        assertTrue(isGifHeader("GIF87a".toByteArray(Charsets.US_ASCII)))
        assertTrue(isGifHeader("GIF89a".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun rejectsNonGifAndTruncatedHeaders() {
        assertFalse(isGifHeader(byteArrayOf()))
        assertFalse(isGifHeader("GIF89".toByteArray(Charsets.US_ASCII)))
        assertFalse(isGifHeader(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A)))
    }
}
