package com.grayguava.legato.addonservice

import com.grayguava.sourcegato.api.addons.AddonCandidate
import com.grayguava.sourcegato.api.addons.AddonQualityTier
import com.grayguava.sourcegato.api.addons.DeclaredFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonMatchTest {

    private fun candidate(
        title: String,
        artist: String,
        durationMs: Long? = 180_000,
    ) = AddonCandidate(id = "1", title = title, artist = artist, durationMs = durationMs)

    @Test fun sameRecordingMatchesDespiteBracketedSuffix() {
        assertTrue(AddonService.matches(candidate("Song (Remastered 2024)", "The Artist"), "Song", "Artist", 180_000))
    }

    @Test fun featuringTailsDoNotBreakTheTitleMatch() {
        assertTrue(AddonService.matches(candidate("Song feat. Someone", "Artist feat. Someone"), "Song", "Artist", 180_000))
    }

    @Test fun differentTitleDoesNotMatch() {
        assertFalse(AddonService.matches(candidate("Other Song", "Artist"), "Song", "Artist", 180_000))
    }

    @Test fun differentArtistDoesNotMatch() {
        assertFalse(AddonService.matches(candidate("Song", "Someone Else"), "Song", "Artist", 180_000))
    }

    @Test fun aDifferentCutDoesNotMatch() {
        assertFalse(AddonService.matches(candidate("Song", "Artist", durationMs = 90_000), "Song", "Artist", 180_000))
    }

    @Test fun unknownDurationsMatchOnTitleAndArtist() {
        assertTrue(AddonService.matches(candidate("Song", "Artist", durationMs = null), "Song", "Artist", null))
    }

    @Test fun probeReasonsDropTheirLongUrls() {
        assertEquals(
            "Error: HTTP 401",
            AddonService.shortenReason("HTTP 401 for https://legato-addon.pages.dev/api/v1/token/secret-token/search?q=x"),
        )
        assertEquals(
            "Failed to connect to legato-addon.pages.dev",
            AddonService.shortenReason("Failed to connect to https://legato-addon.pages.dev/api/v1/token/secret"),
        )
        assertEquals("No manifest at that URL", AddonService.shortenReason("No manifest at that URL"))
    }

    @Test fun tiersFollowTheKbpsCeiling() {
        assertEquals(AddonQualityTier.LOSSLESS, AddonService.tierFor(Int.MAX_VALUE))
        assertEquals(AddonQualityTier.HIGH, AddonService.tierFor(256))
        assertEquals(AddonQualityTier.HIGH, AddonService.tierFor(128))
        assertEquals(AddonQualityTier.LOW, AddonService.tierFor(64))
    }

    /** A minimal FLAC head: magic, STREAMINFO header, then sr/channels/bit-depth/total-samples packed. */
    private fun flacHead(sampleRate: Int = 44_100, bitDepth: Int = 16, seconds: Int = 180): ByteArray {
        val head = ByteArray(64)
        "fLaC".toByteArray(Charsets.US_ASCII).copyInto(head)
        head[4] = 0x80.toByte() // last-metadata-block, STREAMINFO
        head[7] = 34 // STREAMINFO length
        val total = sampleRate.toLong() * seconds
        head[18] = (sampleRate shr 12).toByte()
        head[19] = (sampleRate shr 4).toByte()
        head[20] = (((sampleRate and 0xF) shl 4) or (1 shl 1) or ((bitDepth - 1) shr 4)).toByte()
        head[21] = ((((bitDepth - 1) and 0xF) shl 4) or ((total shr 32) and 0xF).toInt()).toByte()
        head[22] = (total shr 24).toByte()
        head[23] = (total shr 16).toByte()
        head[24] = (total shr 8).toByte()
        head[25] = total.toByte()
        return head
    }

    @Test fun aGenuineFlacVerifiesAsLossless() {
        val format = DeclaredFormat(codec = "flac", sampleRateHz = 44_100, bitDepth = 16)
        assertTrue(verified(flacHead(), format, AddonQualityTier.LOSSLESS, candidateDurationMs = 180_000))
    }

    @Test fun aFlacOfTheWrongLengthDoesNotVerify() {
        val format = DeclaredFormat(codec = "flac", sampleRateHz = 44_100, bitDepth = 16)
        assertFalse(verified(flacHead(seconds = 60), format, AddonQualityTier.LOSSLESS, candidateDurationMs = 180_000))
    }

    @Test fun lossyBytesDoNotPassAsLossless() {
        val mp3 = byteArrayOf(0x49, 0x44, 0x33, 0x03, 0x00) + ByteArray(32)
        val format = DeclaredFormat(codec = "flac")
        assertFalse(verified(mp3, format, AddonQualityTier.LOSSLESS, candidateDurationMs = 180_000))
    }

    @Test fun declaredBitDepthContradictedByBytesFailsLossless() {
        val format = DeclaredFormat(codec = "flac", bitDepth = 24)
        assertFalse(verified(flacHead(bitDepth = 16), format, AddonQualityTier.LOSSLESS, candidateDurationMs = 180_000))
    }
}
