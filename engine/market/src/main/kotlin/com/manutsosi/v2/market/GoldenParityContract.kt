package com.manutsosi.v2.market

import com.manutsosi.v2.model.SetupStatus

/**
 * Minimal normalized output used by future JS-oracle -> Kotlin parity fixtures.
 * Equality of every field here is mandatory for a fixture to pass.
 */
data class GoldenDecision(
    val snapshotId: String,
    val setupStatus: SetupStatus,
    val score: Int,
    val direction: MarketDirection,
    val target3Feasible: Boolean,
    val target4Feasible: Boolean,
    val reasonCodes: List<String>
)

object GoldenParityContract {
    fun project(snapshot: CanonicalDecisionSnapshot): GoldenDecision = GoldenDecision(
        snapshotId = snapshot.snapshotId,
        setupStatus = snapshot.setupStatus,
        score = snapshot.score,
        direction = snapshot.direction,
        target3Feasible = snapshot.target3.feasible,
        target4Feasible = snapshot.target4.feasible,
        reasonCodes = snapshot.reasonCodes
    )
}
