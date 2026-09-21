package com.manutsosi.v2.research

data class BacktestMetrics(
    val sampleSize: Int,
    val winRate: Double?,
    val profitFactor: Double?,
    val expectancyR: Double?,
    val maxDrawdownPct: Double?,
    val medianR: Double?
) {
    init {
        require(sampleSize >= 0)
        require(winRate == null || winRate in 0.0..1.0)
        require(profitFactor == null || profitFactor >= 0.0)
        require(maxDrawdownPct == null || maxDrawdownPct >= 0.0)
    }
}

data class ResearchReport(
    val experimentId: String,
    val policyVersion: String,
    val datasetId: String,
    val metrics: BacktestMetrics,
    val notes: List<String>,
    val generatedAtMs: Long
) {
    init {
        require(experimentId.isNotBlank())
        require(policyVersion.isNotBlank())
        require(datasetId.isNotBlank())
        require(notes.none { it.isBlank() })
        require(generatedAtMs >= 0)
    }
}
