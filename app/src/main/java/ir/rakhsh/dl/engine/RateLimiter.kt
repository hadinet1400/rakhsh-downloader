package ir.rakhsh.dl.engine

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A shared token bucket. Every connection asks for permission before writing a block,
 * which keeps the total transfer rate at or below the configured limit.
 */
class RateLimiter(private val rateProvider: () -> Long) {

    constructor(bytesPerSecond: Long) : this({ bytesPerSecond })

    private val mutex = Mutex()
    private var nextFreeNanos = 0L

    suspend fun acquire(bytes: Int) {
        // Read the rate on every block so the background-only limit can kick in mid-download.
        val rate = rateProvider()
        if (rate <= 0 || bytes <= 0) return
        val waitNanos = mutex.withLock {
            val now = System.nanoTime()
            val start = maxOf(nextFreeNanos, now)
            nextFreeNanos = start + bytes * 1_000_000_000L / rate
            start - now
        }
        if (waitNanos > 0) delay(waitNanos / 1_000_000)
    }
}
