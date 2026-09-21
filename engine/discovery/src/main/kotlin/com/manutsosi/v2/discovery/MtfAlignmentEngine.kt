package com.manutsosi.v2.discovery

import com.manutsosi.v2.model.Timeframe

data class TimeframeBias(
    val timeframe: Timeframe,
    val bias: DiscoveryBias,
    val weight: Double = 1.0
) {
    init { require(weight > 0.0) }
}

data class MtfAlignment(
    val score: Double,
    val dominantBias: DiscoveryBias,
    val conflict: Boolean,
    val bullishWeight: Double,
    val bearishWeight: Double,
    val neutralWeight: Double
) {
    init { require(score in -1.0..1.0) }
}

object MtfAlignmentEngine {
    fun evaluate(inputs: List<TimeframeBias>): MtfAlignment {
        require(inputs.isNotEmpty())
        require(inputs.map { it.timeframe }.distinct().size == inputs.size)

        val bull = inputs.filter { it.bias == DiscoveryBias.BULLISH }.sumOf { it.weight }
        val bear = inputs.filter { it.bias == DiscoveryBias.BEARISH }.sumOf { it.weight }
        val neutral = inputs.filter { it.bias == DiscoveryBias.NEUTRAL }.sumOf { it.weight }
        val total = bull + bear + neutral
        val score = (bull - bear) / total

        val dominant = when {
            bull > bear && bull > neutral -> DiscoveryBias.BULLISH
            bear > bull && bear > neutral -> DiscoveryBias.BEARISH
            else -> DiscoveryBias.NEUTRAL
        }

        return MtfAlignment(
            score = score.coerceIn(-1.0, 1.0),
            dominantBias = dominant,
            conflict = bull > 0.0 && bear > 0.0,
            bullishWeight = bull,
            bearishWeight = bear,
            neutralWeight = neutral
        )
    }
}
