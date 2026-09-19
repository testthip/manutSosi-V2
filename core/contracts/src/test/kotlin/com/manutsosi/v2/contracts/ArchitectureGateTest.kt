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
        val reflectionTokens=listOf("MarketDecision::class","Class.forName(","getDeclaredConstructor(","getDeclaredMethod(","setAccessible(","isAccessible = true","kotlin.reflect")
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

    @Test fun V09_P2D_006_ci_executes_persistence_and_ui_boundary_gates() {
        val workflow = read(".github/workflows/android-build.yml")
        assertTrue(workflow.contains("python scripts/check-persistence-boundary.py"))
        assertTrue(workflow.contains("python scripts/check-ui-boundary.py"))
    }

    @Test fun V09_P2D_007_ci_tests_market_adjacent_modules_and_data_local() {
        val workflow = read(".github/workflows/android-build.yml")
        assertTrue(workflow.contains(":engine:discovery:test"))
        assertTrue(workflow.contains(":engine:portfolio:test"))
        assertTrue(workflow.contains(":data:local:testDebugUnitTest"))
    }

    @Test fun V09_P2D_008_acceptance_checker_rejects_trivial_name_only_v09_tests() {
        val checker = read("scripts/check-acceptance-coverage.py")
        assertTrue(checker.contains("def self_test():"))
        assertTrue(checker.contains("assertTrue(true)"))
        assertTrue(checker.contains("Weak/trivial v0.9 acceptance tests"))
        assertTrue(checker.contains("meaningful_v09_test"))
    }

    @Test fun V09_P2D_009_android_artifact_identity_tracks_v09_development_line() {
        val build = read("app/build.gradle.kts")
        assertTrue(build.contains("versionCode = 5"))
        assertTrue(build.contains("versionName = \"0.9.0-dev\""))
    }

}
