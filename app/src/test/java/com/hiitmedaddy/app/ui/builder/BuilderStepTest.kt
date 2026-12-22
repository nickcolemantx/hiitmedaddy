package com.hiitmedaddy.app.ui.builder

import com.hiitmedaddy.core.model.MAX_DURATION_SEC
import org.junit.Assert.assertEquals
import org.junit.Test

class BuilderStepTest {

    @Test
    fun `steps by five seconds`() {
        assertEquals(25, BuilderViewModel.stepped(20, 1))
        assertEquals(15, BuilderViewModel.stepped(20, -1))
    }

    @Test
    fun `typed values snap to the five second grid when stepped`() {
        assertEquals(25, BuilderViewModel.stepped(23, 1))
        assertEquals(20, BuilderViewModel.stepped(23, -1))
    }

    @Test
    fun `durations are clamped`() {
        assertEquals(5, BuilderViewModel.clampDuration(0, min = 5))
        assertEquals(0, BuilderViewModel.clampDuration(-5, min = 0))
        assertEquals(MAX_DURATION_SEC, BuilderViewModel.clampDuration(1_000_000, min = 0))
    }
}
