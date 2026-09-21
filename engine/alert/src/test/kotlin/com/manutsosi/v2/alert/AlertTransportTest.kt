package com.manutsosi.v2.alert

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AlertTransportTest {
    private class RecordingTransport : AlertTransport {
        val events = mutableListOf<AlertEvent>()
        override fun send(event: AlertEvent) {
            events += event
        }
    }

    @Test
    fun ALT_TX_001_emitDecisionReachesLocalRecorderOnce() {
        val transport = RecordingTransport()
        val delivered = AlertDeliveryCoordinator.deliver(
            AlertDecision(
                emit = true,
                kind = AlertKind.READY,
                dedupeKey = "PEPEUSDT|READY|snap",
                nextMemory = AlertTransitionEngineV2.initial(),
                reasonCode = "ENTERED_READY"
            ),
            transport
        )
        assertTrue(delivered)
        assertEquals(1, transport.events.size)
        assertEquals(AlertKind.READY, transport.events.single().kind)
    }

    @Test
    fun ALT_TX_002_suppressedDecisionDoesNotReachTransport() {
        val transport = RecordingTransport()
        val delivered = AlertDeliveryCoordinator.deliver(
            AlertDecision(
                emit = false,
                kind = null,
                dedupeKey = null,
                nextMemory = AlertTransitionEngineV2.initial(),
                reasonCode = "STALE_CANONICAL_SNAPSHOT"
            ),
            transport
        )
        assertFalse(delivered)
        assertTrue(transport.events.isEmpty())
    }
}
