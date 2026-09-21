package com.manutsosi.v2.execution

import com.manutsosi.v2.alert.AlertKind
import com.manutsosi.v2.alert.AlertMemory
import com.manutsosi.v2.alert.AlertTransitionEngineV2
import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.contracts.RecoveryState
import com.manutsosi.v2.discovery.DiscoveryCandidateEnvelope
import com.manutsosi.v2.discovery.DiscoveryDataQualityPolicy
import com.manutsosi.v2.discovery.DiscoverySignal
import com.manutsosi.v2.market.CanonicalDecisionSnapshot
import com.manutsosi.v2.market.EvidenceSummary
import com.manutsosi.v2.market.MarketAvailabilityInput
import com.manutsosi.v2.market.MarketDirection
import com.manutsosi.v2.market.MarketRuntimeAvailability
import com.manutsosi.v2.market.ResistanceAssessment
import com.manutsosi.v2.market.ResistanceState
import com.manutsosi.v2.market.TargetAssessment
import com.manutsosi.v2.market.TimeframeEvidence
import com.manutsosi.v2.model.SetupStatus
import com.manutsosi.v2.model.Timeframe
import com.manutsosi.v2.portfolio.PortfolioCanonicalGateway
import com.manutsosi.v2.portfolio.PortfolioState
import com.manutsosi.v2.portfolio.PositionView
import com.manutsosi.v2.portfolio.RiskPermission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EndToEndPipelineIntegrationTest {

    private fun canonicalReady(id: String = "canonical-ready"): CanonicalDecisionSnapshot {
        val tf15 = TimeframeEvidence(Timeframe.M15, 900L, "BULL", "UP", null, 1.0, null, null, null, null)
        val tf1h = TimeframeEvidence(Timeframe.H1, 900L, "BULL", null, null, 1.0, null, null, null, null)
        val target3 = TargetAssessment("TP3", 103.0, true, listOf("TP3_FEASIBLE"))
        val target4 = TargetAssessment("TP4", 104.0, true, listOf("TP4_FEASIBLE"))
        val ctor = CanonicalDecisionSnapshot::class.java.declaredConstructors.single()
        ctor.isAccessible = true
        return ctor.newInstance(
            id,
            "PEPEUSDT",
            SetupStatus.READY,
            MarketDirection.LONG,
            0,
            target3,
            target4,
            ResistanceAssessment(ResistanceState.OPEN, null),
            EvidenceSummary(tf15, tf1h, false, "FRESH"),
            listOf("TEST_ONLY_CANONICAL"),
            1_000L,
            900L,
            "TEST_ENGINE",
            "TEST_POLICY",
            "TEST_REGISTRY",
            "TEST_CALIBRATION",
            0L,
            1L
        ) as CanonicalDecisionSnapshot
    }

    @Test
    fun E2E_001_discoveryToMarketStopsBeforeDownstreamWhenParityUnverified() {
        val quality = DiscoveryDataQualityPolicy.classify(
            sourceId = "BINANCE_PUBLIC",
            freshness = Freshness.FRESH,
            closedThroughMs = 900L,
            requiredBars = 60,
            availableBars = 100
        )
        val discovery = DiscoveryCandidateEnvelope(
            symbol = "PEPEUSDT",
            timeframe = Timeframe.M15,
            evidence = DiscoverySignal.CANDIDATE,
            quality = quality,
            discoveredAtMs = 1_000L
        )
        assertTrue(discovery.mayForwardToMarket)

        val market = MarketRuntimeAvailability.evaluate(
            MarketAvailabilityInput(
                recoveryState = RecoveryState.ACTIVE,
                unresolvedGaps = 0,
                freshness = Freshness.FRESH,
                symbolTradable = true,
                contextRequired = true,
                contextAvailable = true,
                contextHardBlocked = false,
                evaluatedAtMs = 1_000L
            )
        )

        assertTrue(market.mayEvaluateTechnicalEvidence)
        assertFalse(market.canonicalSnapshotAvailable)
        assertTrue("ORACLE_PARITY_UNVERIFIED" in market.reasonCodes)
    }

    @Test
    fun E2E_002_canonicalReadyComposesPortfolioExecutionAndAlertContracts() {
        val market = canonicalReady()
        val portfolio = PortfolioCanonicalGateway.evaluateEntry(
            market = market,
            state = PortfolioState(
                equity = 10_000.0,
                availableCash = 10_000.0,
                openRiskAmount = 0.0,
                positions = emptyList()
            ),
            entryPrice = 100.0,
            stopPrice = 96.0
        )
        assertEquals(RiskPermission.ALLOWED, portfolio.riskPermission)

        val plan = PaperTradePlan(
            symbol = market.symbol,
            units = portfolio.positionSizeUnits,
            intendedEntryPrice = 100.0,
            stopPrice = 96.0,
            tp1Price = 103.0,
            tp1Fraction = 0.5,
            tp2Price = 106.0,
            tp2Fraction = 0.5
        )
        val execution = PaperExecutionSimulatorV1.simulateAuthorized(portfolio, plan)
        assertTrue(execution is PaperExecutionResult.Simulated)

        val alert = AlertTransitionEngineV2.evaluateCanonical(
            previous = AlertMemory(SetupStatus.WATCH, "prior-watch", null, null),
            current = market,
            freshness = Freshness.FRESH,
            nowMs = 1_100L
        )
        assertTrue(alert.emit)
        assertEquals(AlertKind.READY, alert.kind)
    }

    @Test
    fun E2E_003_portfolioDeniedDoesNotChangeMarketReadyOrPermitExecution() {
        val market = canonicalReady("ready-denied")
        val portfolio = PortfolioCanonicalGateway.evaluateEntry(
            market = market,
            state = PortfolioState(
                equity = 10_000.0,
                availableCash = 1_000.0,
                openRiskAmount = 0.0,
                positions = listOf(
                    PositionView("OTHERUSDT", 500.0, 20.0, 0.0, 0, null)
                )
            ),
            entryPrice = 100.0,
            stopPrice = 96.0
        )

        assertEquals(SetupStatus.READY, market.setupStatus)
        assertEquals(RiskPermission.DENIED, portfolio.riskPermission)

        val plan = PaperTradePlan(
            symbol = market.symbol,
            units = 1.0,
            intendedEntryPrice = 100.0,
            stopPrice = 96.0,
            tp1Price = 103.0,
            tp1Fraction = 0.5,
            tp2Price = 106.0,
            tp2Fraction = 0.5
        )
        val execution = PaperExecutionSimulatorV1.simulateAuthorized(portfolio, plan)
        assertTrue(execution is PaperExecutionResult.NotEligible)
        assertEquals(
            ExecutionEligibilityReason.PORTFOLIO_DENIED,
            (execution as PaperExecutionResult.NotEligible).reason
        )
    }

    @Test
    fun E2E_004_staleCanonicalSnapshotCannotEmitAlert() {
        val alert = AlertTransitionEngineV2.evaluateCanonical(
            previous = AlertMemory(SetupStatus.WATCH, "prior", null, null),
            current = canonicalReady("stale"),
            freshness = Freshness.STALE,
            nowMs = 1_100L
        )
        assertFalse(alert.emit)
        assertEquals("STALE_CANONICAL_SNAPSHOT", alert.reasonCode)
    }
}
