package ir.rakhsh.dl.engine

/**
 * Decides how a file is sliced before any byte moves.
 *
 * Kept pure so the split rules are testable without a network or a device: the engine only
 * turns these ranges into parts.
 */
object PartPlanner {

    const val MIN_CHUNK_BYTES = 1L * 1024 * 1024
    const val SMALLEST_CHUNK_BYTES = 256L * 1024
    const val LARGEST_CHUNK_BYTES = 8L * 1024 * 1024
    const val MAX_CHUNKS = 256

    /**
     * @param minChunkBytes smallest slice the planner may create; the user tunes this in
     * settings so small files can split more and huge files can use fewer, larger parts.
     * @return half-open ranges covering `0 until total`, in order, without gaps.
     */
    fun plan(
        total: Long,
        connections: Int,
        smartSplit: Boolean,
        rangesSupported: Boolean,
        minChunkBytes: Long = MIN_CHUNK_BYTES,
    ): List<LongRange> {
        if (total <= 0) return emptyList()
        val chunkFloor = minChunkBytes.coerceIn(SMALLEST_CHUNK_BYTES, LARGEST_CHUNK_BYTES)
        if (!rangesSupported || total < chunkFloor * 2) {
            return listOf(0L until total)
        }

        val availableChunks = (total / chunkFloor).toInt().coerceAtLeast(1)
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
