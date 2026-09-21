package com.manutsosi.v2.alert

import com.manutsosi.v2.model.SetupStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AlertTransitionEngineV2Test {

    private fun view(id: String, status: SetupStatus, at: Long = 1_000L) =
        AlertMarketView("PEPEUSDT", id, status, at)

    @Test
    fun P3G_001_watchToReadyEmitsReady() {
        val p = AlertMemory(SetupStatus.WATCH, "a", null, null)
        val d = AlertTransitionEngineV2.evaluate(p, view("b", SetupStatus.READY), 1_000L)
        assertTrue(d.emit)
        assertEquals(AlertKind.READY, d.kind)
    }

    @Test
    fun P3G_002_duplicateSnapshotDoesNotEmit() {
        val p = AlertMemory(SetupStatus.READY, "same", 900L, null)
        val d = AlertTransitionEngineV2.evaluate(p, view("same", SetupStatus.READY), 1_000L)
        assertFalse(d.emit)
        assertEquals("DUPLICATE_SNAPSHOT", d.reasonCode)
    }

    @Test
    fun P3G_003_readyCooldownPreventsRapidReentrySpam() {
        val p = AlertMemory(SetupStatus.WATCH, "a", 900L, null)
        val d = AlertTransitionEngineV2.evaluate(
            p,
            view("b", SetupStatus.READY),
            1_000L,
            AlertPolicyV2(readyCooldownMs = 500L)
        )
        assertFalse(d.emit)
        assertEquals("READY_COOLDOWN", d.reasonCode)
    }

    @Test
    fun P3G_004_leavingReadyEmitsInvalidationImmediately() {
        val p = AlertMemory(SetupStatus.READY, "a", 900L, null)
        val d = AlertTransitionEngineV2.evaluate(p, view("b", SetupStatus.WATCH), 1_000L)
        assertTrue(d.emit)
        assertEquals(AlertKind.INVALIDATED, d.kind)
    }

    @Test
    fun P3G_005_enteringBlockedEmitsBlocked() {
        val p = AlertMemory(SetupStatus.WATCH, "a", null, null)
        val d = AlertTransitionEngineV2.evaluate(p, view("b", SetupStatus.BLOCKED), 1_000L)
        assertTrue(d.emit)
        assertEquals(AlertKind.BLOCKED, d.kind)
    }

    @Test
    fun P3G_006_policyIsVersioned() {
        assertEquals("P3G_ALERT_V2", AlertPolicyV2().version)
    }
}
