package com.hptunnel.vpn.core

import java.nio.ByteBuffer
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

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
        val buffer = buffers.poll()
        if (buffer == null) {
            exhausted.incrementAndGet()
            return null
        }
        buffer.clear()
        acquired.incrementAndGet()
        return Lease(buffer) {
            buffer.clear()
            check(buffers.offer(buffer)) { "Packet buffer pool over-release detected." }
            returned.incrementAndGet()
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
