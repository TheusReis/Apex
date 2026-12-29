package com.nuvio.app.features.player

import kotlin.test.*

class VideoSignalTest {
    private fun info(vararg values: Pair<String, String>): PlayerMediaInfo {
        val properties = values.toMap()
        return mpvMediaInfo(properties::get)
    }

    @Test fun hardwareSurfaceUsesUnderlyingFormat() {
        val video = info("video-params/pixelformat" to "d3d11", "video-params/hw-pixelformat" to "nv12",
            "hwdec-current" to "d3d11va", "video-params/gamma" to "bt.1886")
        assertEquals(8, video.bitDepth)
        assertEquals("SDR · 8 bit", video.sourceFormat)
        assertEquals("D3D11VA", video.decoder)
        assertTrue(video.hdr.isEmpty())
    }

    @Test fun avoidsGuessingFromUnrelatedDigits() {
        for ((format, depth) in mapOf("nv12" to 8, "P010LE" to 10, "p012le" to 12, "yuv420p10le" to 10,
            "yuv444p12be" to 12, "gbrp16le" to 16, "d3d12" to null, "cuda" to null)) {
            assertEquals(depth, info("video-params/pixelformat" to format).bitDepth, format)
        }
    }

    @Test fun dolbyVisionDoesNotAlsoClaimHdr10() {
        for (profile in listOf(5, 7, 8)) {
            val video = info("current-tracks/video/dolby-vision-profile" to profile.toString(),
                "video-params/gamma" to "pq", "video-params/hw-pixelformat" to "p010")
            assertEquals(listOf("DV"), video.hdr)
            assertEquals("Dolby Vision P$profile · 10 bit", video.sourceFormat)
        }
        assertEquals("Dolby Vision", info("video-params/colormatrix" to "dolbyvision").sourceFormat)
    }

    @Test fun emptyAndInvalidProfilesAreNotDolbyVision() {
        for (profile in listOf("", "0", "-1", "unknown")) {
            val video = info("current-tracks/video/dolby-vision-profile" to profile, "video-params/gamma" to "pq")
            assertEquals("HDR · PQ", video.sourceFormat)
            assertEquals(listOf("HDR10"), video.hdr)
        }
        assertEquals("HDR · HLG", info("video-params/gamma" to "hlg").sourceFormat)
        assertNull(info("video-params/gamma" to "unknown").sourceFormat)
    }

    @Test fun conversionAndSourceAreSeparate() {
        val video = info("video-params/gamma" to "bt.1886", "vf" to
            "d3d11vpp=scale=2:scaling-mode=nvidia:format=x2bgr10:nvidia-true-hdr,format=x2bgr10:transfer=pq")
        assertEquals("SDR", video.sourceFormat)
        assertEquals("RTX VSR + RTX HDR", video.videoFilters)
        assertNull(info().decoder)
        assertNull(info("vf" to "format=yuv420p").videoFilters)
        assertEquals("CPU", info("hwdec-current" to "no").decoder)
    }
}
