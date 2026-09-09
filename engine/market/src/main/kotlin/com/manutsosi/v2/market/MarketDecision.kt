package com.manutsosi.v2.market

import com.manutsosi.v2.model.SetupStatus

/** Publicly readable canonical decision. Only :engine:market may construct it. */
class MarketDecision internal constructor(
    val snapshotId: String,
    val symbol: String,
    val setupStatus: SetupStatus,
    val evaluatedAtMs: Long
)

/** Internal authoring seam reserved for the future canonical evaluator inside :engine:market. */
internal object MarketDecisionAuthor {
    fun author(snapshotId: String, symbol: String, setupStatus: SetupStatus, evaluatedAtMs: Long): MarketDecision =
        MarketDecision(snapshotId, symbol, setupStatus, evaluatedAtMs)
}
