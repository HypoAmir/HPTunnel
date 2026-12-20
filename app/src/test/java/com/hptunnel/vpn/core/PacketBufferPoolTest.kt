package com.hptunnel.vpn.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

class PacketBufferPoolTest {
    @Test
    fun poolIsBoundedAndReportsExhaustion() {
        val pool = PacketBufferPool(capacity = 2, bufferSize = 1024, direct = false)

        val first = pool.tryAcquire()
        val second = pool.tryAcquire()

        assertNotNull(first)
        assertNotNull(second)
        assertNull(pool.tryAcquire())
        assertEquals(0, pool.snapshot().available)
        assertEquals(2, pool.snapshot().inUse)
        assertEquals(1L, pool.snapshot().exhausted)

        first!!.close()
        second!!.close()
        assertEquals(2, pool.snapshot().available)
    }

    @Test
    fun leaseCanOnlyReturnItsBufferOnce() {
        val pool = PacketBufferPool(capacity = 1, bufferSize = 128, direct = false)
        val lease = pool.tryAcquire()!!

        lease.buffer.put(byteArrayOf(1, 2, 3))
        lease.close()
        lease.close()

        assertEquals(1, pool.snapshot().available)
        assertEquals(1L, pool.snapshot().returned)
        val reused = pool.tryAcquire()!!
        assertEquals(0, reused.buffer.position())
        reused.close()
    }

    @Test
    fun poolUsesConfiguredBufferSize() {
        val pool = PacketBufferPool(capacity = 1, bufferSize = 4096, direct = true)
        val lease = pool.tryAcquire()!!

        assertEquals(4096, lease.buffer.capacity())
        assertEquals(true, lease.buffer.isDirect)
        lease.close()
    }
    @Test
    fun suspendingAcquireWaitsForReturnedBuffer() = runBlocking {
        val pool = PacketBufferPool(capacity = 1, bufferSize = 256, direct = false)
        val first = pool.acquire()
        var secondAcquired = false

        val waiter = launch {
            pool.acquire().use {
                secondAcquired = true
            }
        }

        yield()
        assertEquals(false, secondAcquired)
        first.close()
        waiter.join()

        assertEquals(true, secondAcquired)
        assertEquals(1, pool.snapshot().available)
        assertEquals(2L, pool.snapshot().acquired)
        assertEquals(2L, pool.snapshot().returned)
    }

}
