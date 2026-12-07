package ir.rakhsh.dl.engine.dash

import java.net.URI

data class DashSegment(
    val url: String,
    val index: Int,
    /** Byte offset when the manifest uses a SegmentBase index; -1 means a whole file. */
    val rangeStart: Long = -1,
    val rangeEnd: Long = -1,
)

data class DashStream(
    val segments: List<DashSegment>,
    val bandwidth: Long,
    val mimeType: String?,
    val width: Int,
    val height: Int,
)

/**
 * Minimal MPD reader. It covers the two shapes real sites serve: a single file per
 * representation (SegmentBase) and a numbered series of chunks (SegmentList/SegmentTemplate).
 *
 * Full live-dynamic manifests with time-based templates are out of scope on purpose: the
 * template maths needs a full clock model and would be a source of silent corruption.
 */
object DashManifest {

    fun isDash(url: String): Boolean {
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return path.endsWith(".mpd")
    }

    fun parse(text: String, baseUrl: String): DashStream {
        val representations = mutableListOf<Representation>()
        var documentBase = baseUrl
        var current: Representation? = null
        // Text between tags; only BaseURL needs it.
        var pendingText: StringBuilder? = null

        val handler = object : org.xml.sax.helpers.DefaultHandler() {
            override fun startElement(
                uri: String?,
                localName: String?,
                qName: String?,
                attributes: org.xml.sax.Attributes,
            ) {
                val name = (localName ?: qName).orEmpty().substringAfter(':')
                when (name) {
                    "BaseURL" -> pendingText = StringBuilder()

                    "Representation" -> {
                        current = Representation(
                            id = attributes.getValue("id"),
                            bandwidth = attributes.getValue("bandwidth")?.toLongOrNull() ?: 0L,
                            mimeType = attributes.getValue("mimeType"),
                            width = attributes.getValue("width")?.toIntOrNull() ?: 0,
                            height = attributes.getValue("height")?.toIntOrNull() ?: 0,
                            baseUrl = documentBase,
                        )
                    }

                    "SegmentBase" -> current?.indexRange = attributes.getValue("indexRange")

                    "SegmentList" -> current?.usesSegmentList = true

                    "SegmentTemplate" -> current?.let { representation ->
                        // Manifests in the wild put the useful template last; the latest wins.
                        attributes.getValue("media")?.let { representation.media = it }
                        attributes.getValue("startNumber")?.toIntOrNull()
                            ?.let { representation.startNumber = it }
                        attributes.getValue("timescale")?.toLongOrNull()
                            ?.let { representation.timescale = it }
                    }

                    "SegmentURL" -> current?.let { representation ->
                        attributes.getValue("media")?.let(representation.segmentUrls::add)
                    }

                    "S" -> current?.let { representation ->
                        val start = attributes.getValue("t")?.toLongOrNull()
                        val duration = attributes.getValue("d")?.toLongOrNull()
                        val repeat = attributes.getValue("r")?.toIntOrNull() ?: 0
                        if (start != null && duration != null) {
                            representation.timeline.add(Triple(start, duration, repeat))
                        }
                    }
                }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
                pendingText?.append(ch, start, length)
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val name = (localName ?: qName).orEmpty().substringAfter(':')
                when (name) {
                    "BaseURL" -> {
                        val value = pendingText?.toString()?.trim().orEmpty()
                        pendingText = null
                        if (value.isNotEmpty()) {
                            val representation = current
                            if (representation != null) {
                                representation.baseUrl = resolve(representation.baseUrl, value)
                            } else {
                                documentBase = resolve(documentBase, value)
                            }
                        }
                    }

                    "Representation" -> {
                        current?.let { representations += it }
                        current = null
                    }
                }
            }
        }

        val factory = javax.xml.parsers.SAXParserFactory.newInstance().apply {
            isNamespaceAware = true
        }
        factory.newSAXParser().parse(
            text.byteInputStream(),
            handler,
        )

        val best = representations
            .filter { it.hasSegments() }
            .maxByOrNull { it.bandwidth }
            ?: throw IllegalArgumentException("No usable representation in the manifest")

        return DashStream(
            segments = best.segments(),
            bandwidth = best.bandwidth,
            mimeType = best.mimeType,
            width = best.width,
            height = best.height,
        )
    }

    private fun resolve(base: String, reference: String): String =
        runCatching { URI(base).resolve(reference).toString() }.getOrDefault(reference)

    private class Representation(
        val id: String?,
        val bandwidth: Long,
        val mimeType: String?,
        val width: Int,
        val height: Int,
        var baseUrl: String,
    ) {
        var indexRange: String? = null
        var usesSegmentList = false
        var media: String? = null
        var startNumber: Int = 1
        var timescale: Long = 1
        val segmentUrls = mutableListOf<String>()
        val timeline = mutableListOf<Triple<Long, Long, Int>>()

        fun hasSegments(): Boolean =
            baseUrl.isNotBlank() && (segmentUrls.isNotEmpty() || media != null || timeline.isEmpty())

        fun segments(): List<DashSegment> {
            // A single file with an index range: one range request for the whole media.
            if (indexRange != null) {
                val (start, end) = parseRange(indexRange!!)
                return listOf(DashSegment(baseUrl, 0, start, end))
            }

            if (segmentUrls.isNotEmpty()) {
                return segmentUrls.mapIndexed { index, url ->
                    DashSegment(resolve(baseUrl, url), index)
                }
            }

            val template = media
            if (template != null) {
                val count = timeline.sumOf { it.third + 1 }.takeIf { it > 0 } ?: 1
                return (0 until count).map { index ->
                    val number = startNumber + index
                    // DASH placeholders are literal text, not Kotlin templates.
                    // The padded form must be tried first, or the plain one eats its prefix.
                    val url = template
                        .replace(NUMBER_PADDED, "%05d".format(number))
                        .replace(NUMBER, number.toString())
                        .replace(REPRESENTATION_ID, id.orEmpty())
                    DashSegment(resolve(baseUrl, url), index)
                }
            }

            return listOf(DashSegment(baseUrl, 0))
        }

        private companion object {
            const val NUMBER = "\u0024Number\u0024"
            const val NUMBER_PADDED = "\u0024Number%05d\u0024"
            const val REPRESENTATION_ID = "\u0024RepresentationID\u0024"
        }

        private fun parseRange(range: String): Pair<Long, Long> {
            val parts = range.split('-')
            val start = parts.getOrNull(0)?.toLongOrNull() ?: 0L
            val end = parts.getOrNull(1)?.toLongOrNull() ?: -1L
            return start to end
        }
    }
}
