package com.hptunnel.vpn.core

import java.nio.ByteBuffer
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Semaphore

/**
 * Fixed-capacity packet buffer pool for the unified data path.
 *
 * The pool never allocates on acquire. If it is empty, the caller must apply
 * backpressure (pause its reader or wait for a returned lease) instead of
 * allocating unbounded temporary buffers. Each lease returns its buffer exactly
 * once, even if close() is called more than once.
 */
class PacketBufferPool(
    capacity: Int = DEFAULT_CAPACITY,
    bufferSize: Int = DEFAULT_BUFFER_SIZE,
    direct: Boolean = true
) {
    private val buffers: ArrayBlockingQueue<ByteBuffer>
    private val acquired = AtomicLong(0)
    private val returned = AtomicLong(0)
    private val exhausted = AtomicLong(0)
    private val permits = Semaphore(capacity)

    val capacity: Int = capacity
    val bufferSize: Int = bufferSize

    init {
        require(capacity > 0) { "Pool capacity must be positive." }
        require(bufferSize > 0) { "Buffer size must be positive." }
        buffers = ArrayBlockingQueue(capacity)
        repeat(capacity) {
            buffers.add(if (direct) ByteBuffer.allocateDirect(bufferSize) else ByteBuffer.allocate(bufferSize))
        }
    }

    /**
     * Returns immediately. A null result means the pool is exhausted; callers
     * should suspend packet reads or wait for a lease rather than allocate.
     */
    fun tryAcquire(): Lease? {
        if (!permits.tryAcquire()) {
            exhausted.incrementAndGet()
            return null
        }
        val buffer = buffers.poll()
        if (buffer == null) {
            permits.release()
            error("Packet buffer pool permit/queue invariant was violated.")
        }
        return createLease(buffer)
    }

    /**
     * Suspends until a buffer is returned. This is the preferred backpressure
     * path for coroutine-based packet pumps; it never allocates a fallback buffer.
     */
    suspend fun acquire(): Lease {
        permits.acquire()
        val buffer = buffers.poll()
        if (buffer == null) {
            permits.release()
            error("Packet buffer pool permit/queue invariant was violated.")
        }
        return createLease(buffer)
    }

    private fun createLease(buffer: ByteBuffer): Lease {
        buffer.clear()
        acquired.incrementAndGet()
        return Lease(buffer) {
            buffer.clear()
            check(buffers.offer(buffer)) { "Packet buffer pool over-release detected." }
            returned.incrementAndGet()
            permits.release()
        }
    }

    fun snapshot(): Snapshot = Snapshot(
        capacity = capacity,
        available = buffers.size,
        inUse = capacity - buffers.size,
        acquired = acquired.get(),
        returned = returned.get(),
        exhausted = exhausted.get()
    )

    data class Snapshot(
        val capacity: Int,
        val available: Int,
        val inUse: Int,
        val acquired: Long,
        val returned: Long,
        val exhausted: Long
    )

    class Lease internal constructor(
        val buffer: ByteBuffer,
        private val returnToPool: () -> Unit
    ) : AutoCloseable {
        private val closed = AtomicBoolean(false)

        override fun close() {
            if (closed.compareAndSet(false, true)) returnToPool()
        }
    }

    companion object {
        const val DEFAULT_CAPACITY = 48
        const val DEFAULT_BUFFER_SIZE = 16 * 1024
    }
}
