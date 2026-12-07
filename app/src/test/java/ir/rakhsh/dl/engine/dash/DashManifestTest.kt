package ir.rakhsh.dl.engine.dash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashManifestTest {

    private fun mpd(body: String): String = """
        <?xml version="1.0" encoding="UTF-8"?>
        <MPD xmlns="urn:mpeg:dash:schema:mpd:2011" type="static">
          $body
        </MPD>
    """.trimIndent()

    @Test
    fun `single file representation uses the index range`() {
        val text = mpd(
            """
            <Period>
              <AdaptationSet mimeType="video/mp4">
                <Representation id="1" bandwidth="900000" width="1280" height="720">
                  <BaseURL>video.mp4</BaseURL>
                  <SegmentBase indexRange="0-999" />
                </Representation>
              </AdaptationSet>
            </Period>
            """.trimIndent(),
        )

        val stream = DashManifest.parse(text, "https://cdn.example.com/movie/manifest.mpd")

        assertEquals(1, stream.segments.size)
        assertEquals("https://cdn.example.com/movie/video.mp4", stream.segments.single().url)
        assertEquals(0L, stream.segments.single().rangeStart)
        assertEquals(999L, stream.segments.single().rangeEnd)
        assertEquals("video/mp4", stream.mimeType)
    }

    @Test
    fun `highest bandwidth representation wins`() {
        val text = mpd(
            """
            <Period>
              <AdaptationSet mimeType="video/mp4">
                <Representation id="low" bandwidth="300000">
                  <BaseURL>low.mp4</BaseURL>
                </Representation>
                <Representation id="high" bandwidth="3000000" width="1920" height="1080">
                  <BaseURL>high.mp4</BaseURL>
                </Representation>
              </AdaptationSet>
            </Period>
            """.trimIndent(),
        )

        val stream = DashManifest.parse(text, "https://cdn.example.com/m.mpd")

        assertEquals("https://cdn.example.com/high.mp4", stream.segments.single().url)
        assertEquals(1080, stream.height)
    }

    @Test
    fun `segment list expands to individual urls`() {
        val text = mpd(
            """
            <Period>
              <AdaptationSet mimeType="video/mp4">
                <Representation id="1" bandwidth="500000">
                  <SegmentList>
                    <SegmentURL media="chunk0.m4s" />
                    <SegmentURL media="chunk1.m4s" />
                  </SegmentList>
                </Representation>
              </AdaptationSet>
            </Period>
            """.trimIndent(),
        )

        val stream = DashManifest.parse(text, "https://cdn.example.com/path/m.mpd")

        assertEquals(2, stream.segments.size)
        assertEquals("https://cdn.example.com/path/chunk0.m4s", stream.segments[0].url)
        assertEquals("https://cdn.example.com/path/chunk1.m4s", stream.segments[1].url)
    }

    @Test
    fun `segment template numbers the chunks`() {
        val text = mpd(
            """
            <Period>
              <AdaptationSet mimeType="video/mp4">
                <Representation id="v1" bandwidth="800000">
                  <SegmentTemplate media="seg-${'$'}Number${'$'}.m4s" startNumber="1" />
                  <SegmentTemplate timescale="1000" media="seg-${'$'}Number${'$'}.m4s" startNumber="1">
                    <SegmentTimeline>
                      <S t="0" d="4000" r="2" />
                    </SegmentTimeline>
                  </SegmentTemplate>
                </Representation>
              </AdaptationSet>
            </Period>
            """.trimIndent(),
        )

        val stream = DashManifest.parse(text, "https://cdn.example.com/m.mpd")

        assertEquals(3, stream.segments.size)
        assertEquals("https://cdn.example.com/seg-1.m4s", stream.segments[0].url)
        assertEquals("https://cdn.example.com/seg-3.m4s", stream.segments[2].url)
    }

    @Test
    fun `dash detection ignores query strings`() {
        assertTrue(DashManifest.isDash("https://a.com/manifest.mpd?sig=1"))
        assertTrue(!DashManifest.isDash("https://a.com/manifest.m3u8"))
    }
}
