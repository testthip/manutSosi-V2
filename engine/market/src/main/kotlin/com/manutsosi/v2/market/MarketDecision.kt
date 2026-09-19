package com.manutsosi.v2.market

import com.manutsosi.v2.model.SetupStatus

/**
 * Legacy read contract retained only until post-parity downstream migration.
 *
 * Do not add new production consumers. New v0.9 Market work must use
 * CanonicalDecisionSnapshot once the exact RC1 evaluator is verified.
 */
@Deprecated(
    message = "Legacy MarketDecision bridge; do not add new consumers. Migrate after exact RC1 parity.",
    level = DeprecationLevel.WARNING
)
class MarketDecision internal constructor(
    val snapshotId: String,
    val symbol: String,
    val setupStatus: SetupStatus,
    val evaluatedAtMs: Long
)

/** Internal legacy authoring seam retained only for pre-v0.9 compatibility. */
internal object MarketDecisionAuthor {
    fun author(
        snapshotId: String,
        symbol: String,
        setupStatus: SetupStatus,
        evaluatedAtMs: Long
    ): MarketDecision = MarketDecision(snapshotId, symbol, setupStatus, evaluatedAtMs)
}
