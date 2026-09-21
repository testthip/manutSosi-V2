package com.manutsosi.v2.contracts

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CanonicalDownstreamGateTest {
    private fun root(): File {
        var f = File(System.getProperty("user.dir")).absoluteFile
        repeat(8) {
            if (File(f, "settings.gradle.kts").exists()) return f
            f = f.parentFile ?: f
        }
        error("project root not found")
    }

    private fun read(path: String) = File(root(), path).readText()

    @Test
    fun CDS_001_portfolioProductionGatewayAcceptsCanonicalSnapshot() {
        val t = read("engine/portfolio/src/main/kotlin/com/manutsosi/v2/portfolio/PortfolioCanonicalGateway.kt")
        assertTrue(t.contains("CanonicalDecisionSnapshot"))
        assertTrue(t.contains("market.setupStatus"))
    }

    @Test
    fun CDS_002_rawPortfolioRequestsAreInternal() {
        val t = read("engine/portfolio/src/main/kotlin/com/manutsosi/v2/portfolio/PortfolioRiskEngineV1.kt")
        assertTrue(t.contains("internal data class EntryRequest"))
        assertTrue(t.contains("internal data class AddRequest"))
        assertTrue(t.contains("internal object PortfolioRiskEngineV1"))
    }

    @Test
    fun CDS_003_alertProductionApiAcceptsCanonicalSnapshot() {
        val t = read("engine/alert/src/main/kotlin/com/manutsosi/v2/alert/AlertTransitionEngineV2.kt")
        assertTrue(t.contains("fun evaluateCanonical("))
        assertTrue(t.contains("current: CanonicalDecisionSnapshot"))
        assertTrue(t.contains("internal data class AlertMarketView"))
    }

    @Test
    fun CDS_004_executionPublicPathRequiresPortfolioDecision() {
        val t = read("engine/execution/src/main/kotlin/com/manutsosi/v2/execution/PaperExecutionSimulatorV1.kt")
        assertTrue(t.contains("fun simulateAuthorized("))
        assertTrue(t.contains("portfolio: PortfolioDecision"))
        assertTrue(t.contains("internal fun simulate("))
    }

    @Test
    fun CDS_005_noProductionModuleOutsidePortfolioConstructsPortfolioDecision() {
        val bad = root().walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.path.contains("/src/main/") }
            .filter { !it.path.contains("/engine/portfolio/") }
            .filter { it.readText().contains("PortfolioDecision(") }
            .toList()
        assertTrue(bad.isEmpty(), "PortfolioDecision construction outside Portfolio: $bad")
    }

    @Test
    fun CDS_006_legacyMarketDecisionStillCannotExpand() {
        val scanner = read("scripts/check-authority-boundary.py")
        assertTrue(scanner.contains("LEGACY_MARKET_DECISION_CONSUMERS"))
        assertFalse(scanner.contains("engine/execution") && scanner.contains("MarketDecision"))
    }
}
