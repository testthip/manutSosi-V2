package com.manutsosi.v2.contracts

import java.io.File
import kotlin.test.*

class ArchitectureGateTest {
    private fun root(): File {
        var f=File(System.getProperty("user.dir")).absoluteFile
        repeat(8) { if (File(f,"settings.gradle.kts").exists()) return f; f=f.parentFile ?: f }
        error("project root not found")
    }
    private fun read(rel:String)=File(root(),rel).readText()

    @Test fun V2_ARCH_001_discovery_vocabulary_has_no_ready() {
        val text=read("engine/discovery/src/main/kotlin/com/manutsosi/v2/discovery/DiscoverySignal.kt")
        assertFalse(Regex("enum class DiscoverySignal[^}]*READY", RegexOption.DOT_MATCHES_ALL).containsMatchIn(text))
    }
    @Test fun V2_ARCH_002_market_decision_constructor_is_internal() {
        assertTrue(read("engine/market/src/main/kotlin/com/manutsosi/v2/market/MarketDecision.kt").contains("class MarketDecision internal constructor"))
    }
    @Test fun V2_ARCH_003_ui_does_not_construct_canonical_decision() {
        assertFalse(read("app/src/main/java/com/manutsosi/v2/ui/ManutSosiApp.kt").contains("MarketDecision("))
    }
    @Test fun V2_ARCH_004_portfolio_does_not_construct_canonical_decision() {
        assertFalse(read("engine/portfolio/src/main/kotlin/com/manutsosi/v2/portfolio/PortfolioView.kt").contains("MarketDecision("))
    }
    @Test fun V2_ARCH_005_alert_does_not_construct_canonical_decision() {
        assertFalse(read("engine/alert/src/main/kotlin/com/manutsosi/v2/alert/AlertInput.kt").contains("MarketDecision("))
    }
    @Test fun V2_ARCH_006_no_nonmarket_source_constructs_canonical_decision() {
        val bad=root().walkTopDown().filter { it.isFile && it.extension=="kt" && it.path.contains("/src/main/") && !it.path.contains("/engine/market/") && !it.path.contains("/build/") }.filter { it.readText().contains("MarketDecision(") }.toList()
        assertTrue(bad.isEmpty(), "violations=$bad")
    }
    @Test fun V2_ARCH_007_no_authenticated_trading_implementation_in_skeleton() {
        val production=root().walkTopDown().filter { it.isFile && it.extension=="kt" && it.path.contains("/src/main/") }.joinToString("\n") { it.readText() }
        listOf("apiKey", "secretKey", "createOrder", "/api/v3/order").forEach { assertFalse(production.contains(it, ignoreCase=true), "forbidden token=$it") }
    }
    @Test fun V2_ARCH_008_research_has_no_production_state_path() {
        val research=File(root(),"architecture/research")
        val production=if(research.exists()) research.walkTopDown().filter { it.isFile && it.extension=="kt" }.toList() else emptyList()
        assertTrue(production.isEmpty())
    }

    @Test fun V2_ARCH_009_nonmarket_production_cannot_use_reflection_to_author_market_decision() {
        val reflectionTokens=listOf("MarketDecision::class","CanonicalDecisionSnapshot::class","Class.forName(","getDeclaredConstructor(","getDeclaredMethod(","setAccessible(","isAccessible = true","kotlin.reflect")
        val bad=root().walkTopDown().filter { it.isFile && it.extension=="kt" && it.path.contains("/src/main/") && !it.path.contains("/engine/market/") && !it.path.contains("/build/") }.filter {
            val t=it.readText(); reflectionTokens.any(t::contains)
        }.toList()
        assertTrue(bad.isEmpty(), "reflection-capable non-market production paths=$bad")
    }

    @Test fun V2_ARCH_010_recovery_alert_state_is_orchestrator_controlled() {
        val text=read("engine/alert/src/main/kotlin/com/manutsosi/v2/alert/RecoveryAlertPolicy.kt")
        assertTrue(text.contains("data class RecoveryAlertState private constructor"))
        assertTrue(text.contains("fun initial(): RecoveryAlertState"))
    }

    @Test fun V09_P2F_001_authority_scanner_covers_both_canonical_contracts() {
        val checker = read("scripts/check-authority-boundary.py")
        assertTrue(checker.contains("MarketDecision("))
        assertTrue(checker.contains("CanonicalDecisionSnapshot("))
    }

    @Test fun V09_P2F_002_author_seams_remain_market_only() {
        val checker = read("scripts/check-authority-boundary.py")
        assertTrue(checker.contains("MarketDecisionAuthor"))
        assertTrue(checker.contains("CanonicalSnapshotAuthor"))
    }

    @Test fun V09_P2F_003_legacy_market_decision_consumers_are_frozen_to_allowlist() {
        val checker = read("scripts/check-authority-boundary.py")
        assertTrue(checker.contains("LEGACY_MARKET_DECISION_CONSUMERS"))
        assertTrue(checker.contains("engine/alert/src/main/kotlin/com/manutsosi/v2/alert/AlertInput.kt"))
        assertTrue(checker.contains("engine/alert/src/main/kotlin/com/manutsosi/v2/alert/RecoveryAlertPolicy.kt"))
        assertTrue(checker.contains("engine/portfolio/src/main/kotlin/com/manutsosi/v2/portfolio/PortfolioView.kt"))
    }

    @Test fun V09_P2F_004_legacy_market_decision_is_explicitly_deprecated() {
        val legacy = read("engine/market/src/main/kotlin/com/manutsosi/v2/market/MarketDecision.kt")
        assertTrue(legacy.contains("@Deprecated("))
        assertTrue(legacy.contains("do not add new consumers"))
    }

    @Test fun V09_P2F_005_canonical_snapshot_constructor_and_author_remain_internal() {
        val canonical = read("engine/market/src/main/kotlin/com/manutsosi/v2/market/CanonicalDecisionSnapshot.kt")
        assertTrue(canonical.contains("class CanonicalDecisionSnapshot internal constructor"))
        assertTrue(canonical.contains("internal object CanonicalSnapshotAuthor"))
    }

    @Test fun V09_P2F_006_no_new_legacy_market_decision_consumers_exist() {
        val allowed = setOf(
            "engine/alert/src/main/kotlin/com/manutsosi/v2/alert/AlertInput.kt",
            "engine/alert/src/main/kotlin/com/manutsosi/v2/alert/RecoveryAlertPolicy.kt",
            "engine/portfolio/src/main/kotlin/com/manutsosi/v2/portfolio/PortfolioView.kt"
        )
        val bad = root().walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.path.contains("/src/main/") && !it.path.contains("/engine/market/") }
            .map { it.relativeTo(root()).invariantSeparatorsPath to it.readText() }
            .filter { (_, text) -> text.contains("MarketDecision") }
            .map { it.first }
            .filter { it !in allowed }
            .toList()
        assertTrue(bad.isEmpty(), "new legacy MarketDecision consumers=$bad")
    }
}
