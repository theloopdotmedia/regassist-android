package com.theloop.regassist.core.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StableMatchTest {

    private val stable = StableMatch(frames = 2)

    @Test
    fun `a match seen once is not offered`() {
        assertNull(stable.offer("A"))
    }

    @Test
    fun `the same match in two frames in a row is offered`() {
        stable.offer("A")
        assertEquals("A", stable.offer("A"))
    }

    @Test
    fun `a different read starts the count again`() {
        stable.offer("A")
        assertNull(stable.offer("B"))
        assertEquals("B", stable.offer("B"))
    }

    @Test
    fun `a frame with no match breaks the run`() {
        stable.offer("A")
        stable.offer(null)
        assertNull(stable.offer("A"))
    }

    @Test
    fun `reset forgets earlier frames`() {
        stable.offer("A")
        stable.reset()
        assertNull(stable.offer("A"))
    }
}
