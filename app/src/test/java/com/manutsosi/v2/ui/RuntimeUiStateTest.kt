package com.manutsosi.v2.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeUiStateTest {

    @Test
    fun UI_STATE_001_everySectionSupportsAllNonContentStates() {
        RuntimeUiSection.entries.forEach { section ->
            val states = listOf(
                RuntimeUiStatePolicy.loading(section),
                RuntimeUiStatePolicy.empty(section),
                RuntimeUiStatePolicy.error(section),
                RuntimeUiStatePolicy.offline(section),
                RuntimeUiStatePolicy.stale(section),
                RuntimeUiStatePolicy.blocked(section, "TEST_BLOCK", "Blocked for test.")
            )
            assertEquals(
                setOf(
                    RuntimeUiKind.LOADING,
                    RuntimeUiKind.EMPTY,
                    RuntimeUiKind.ERROR,
                    RuntimeUiKind.OFFLINE,
                    RuntimeUiKind.STALE,
                    RuntimeUiKind.BLOCKED
                ),
                states.map { it.kind }.toSet()
            )
            assertTrue(states.all { it.reasonCode.isNotBlank() && it.message.isNotBlank() })
        }
    }

    @Test
    fun UI_STATE_002_currentFailClosedUsesExplicitReasons() {
        val current = RuntimeUiStatePolicy.currentFailClosed()
        assertEquals("ORACLE_PARITY_UNVERIFIED", current.getValue(RuntimeUiSection.DISCOVER).reasonCode)
        assertEquals("CANONICAL_MARKET_DATA_UNAVAILABLE", current.getValue(RuntimeUiSection.CHART).reasonCode)
        assertEquals("CANONICAL_SNAPSHOT_UNAVAILABLE", current.getValue(RuntimeUiSection.PORT).reasonCode)
        assertEquals("CANONICAL_SNAPSHOT_UNAVAILABLE", current.getValue(RuntimeUiSection.ALERTS).reasonCode)
        assertEquals(RuntimeUiKind.CONTENT, current.getValue(RuntimeUiSection.SYSTEM).kind)
    }

    @Test
    fun UI_STATE_003_staleAndOfflineAreNotContent() {
        RuntimeUiSection.entries.forEach { section ->
            assertTrue(RuntimeUiStatePolicy.stale(section).kind != RuntimeUiKind.CONTENT)
            assertTrue(RuntimeUiStatePolicy.offline(section).kind != RuntimeUiKind.CONTENT)
        }
    }
}
