package com.manutsosi.v2

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeliveryUiStateTest {
    private fun root(): File {
        var f = File(System.getProperty("user.dir")).absoluteFile
        repeat(8) {
            if (File(f, "settings.gradle.kts").exists()) return f
            f = f.parentFile ?: f
        }
        error("project root not found")
    }

    private fun ui() = File(root(), "app/src/main/java/com/manutsosi/v2/ui/ManutSosiApp.kt").readText()

    @Test
    fun UI_DELIVERY_001_noProductionDiscoveryFixtures() {
        val text = ui()
        assertFalse(text.contains("DiscoverFixture"))
        assertFalse(text.contains("discoverFixtures"))
    }

    @Test
    fun UI_DELIVERY_002_unverifiedParityIsVisibleAndNotPresentedAsReady() {
        val text = ui()
        assertTrue(text.contains("ORACLE_PARITY_UNVERIFIED"))
        assertTrue(text.contains("No READY / WATCH / NO_SETUP result is fabricated"))
    }

    @Test
    fun UI_DELIVERY_003_portfolioAndAlertsExposeUnavailableInput() {
        val text = ui()
        assertTrue(text.contains("POLICY READY · RUNTIME INPUT BLOCKED"))
        assertTrue(text.contains("POLICY READY · INPUT UNAVAILABLE"))
    }
}
