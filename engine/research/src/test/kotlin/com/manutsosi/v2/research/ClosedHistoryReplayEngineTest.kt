package com.manutsosi.v2.research

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ClosedHistoryReplayEngineTest {

    private fun bar(i: Int): ResearchBar {
        val close = 100.0 + i
        return ResearchBar(
            closeTimeMs = i * 60_000L,
            open = 100.0,
            high = close + 1.0,
            low = 99.0,
            close = close,
            volume = 1000.0
        )
    }

    @Test
    fun RPL_001_evaluatorSeesOnlyHistoryThroughCurrentStep() {
        val bars = (1..5).map(::bar)
        val seenLastTimes = mutableListOf<Long>()
        val steps = ClosedHistoryReplayEngine.run(bars, minimumHistory = 2) { visible ->
            seenLastTimes += visible.last().closeTimeMs
            visible.size
        }
        assertEquals(listOf(2, 3, 4, 5), steps.map { it.output })
        assertEquals(steps.map { it.throughMs }, seenLastTimes)
    }

    @Test
    fun RPL_002_futureBarIsNeverPresentInEarlierPrefix() {
        val bars = (1..4).map(::bar)
        val finalTime = bars.last().closeTimeMs
        val steps = ClosedHistoryReplayEngine.run(bars, minimumHistory = 2) { visible ->
            visible.any { it.closeTimeMs == finalTime }
        }
        assertTrue(steps.dropLast(1).none { it.output })
        assertTrue(steps.last().output)
    }

    @Test
    fun RPL_003_openBarsAreRejected() {
        assertFailsWith<IllegalArgumentException> {
            ResearchBar(
                closeTimeMs = 1L,
                open = 100.0,
                high = 101.0,
                low = 99.0,
                close = 100.0,
                volume = 1.0,
                closed = false
            )
        }
    }

    @Test
    fun RPL_004_outOfOrderBarsAreRejected() {
        val bars = listOf(bar(2), bar(1))
        assertFailsWith<IllegalArgumentException> {
            ClosedHistoryReplayEngine.run(bars, 1) { it.size }
        }
    }
}
