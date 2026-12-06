package app.rakhsh.downloader.engine

/**
 * Decides how a file is sliced before any byte moves.
 *
 * Kept pure so the split rules are testable without a network or a device: the engine only
 * turns these ranges into parts.
 */
object PartPlanner {

    const val MIN_CHUNK_BYTES = 1L * 1024 * 1024
    const val MAX_CHUNKS = 256

    /**
     * @return half-open ranges covering `0 until total`, in order, without gaps.
     */
    fun plan(
        total: Long,
        connections: Int,
        smartSplit: Boolean,
        rangesSupported: Boolean,
    ): List<LongRange> {
        if (total <= 0) return emptyList()
        if (!rangesSupported || total < MIN_CHUNK_BYTES * 2) {
            return listOf(0L until total)
        }

        val availableChunks = (total / MIN_CHUNK_BYTES).toInt().coerceAtLeast(1)
        val wanted = if (smartSplit) {
            availableChunks
                .coerceAtMost(MAX_CHUNKS)
                .coerceAtLeast(connections.coerceAtMost(availableChunks))
        } else {
            connections.coerceAtMost(availableChunks)
        }.coerceAtLeast(1)

        val chunkSize = (total + wanted - 1) / wanted
        val ranges = ArrayList<LongRange>(wanted)
        var start = 0L
        while (start < total) {
            val end = minOf(start + chunkSize, total)
            ranges += start until end
            start = end
        }
        return ranges
    }
}
