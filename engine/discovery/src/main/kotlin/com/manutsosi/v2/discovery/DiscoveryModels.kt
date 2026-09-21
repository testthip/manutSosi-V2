package com.manutsosi.v2.discovery

import com.manutsosi.v2.model.Timeframe

enum class DiscoveryLifecycle { ENTERED, STILL_ACTIVE, LEFT }

enum class DiscoveryBias { BULLISH, BEARISH, NEUTRAL }

enum class PatternFamily { REVERSAL, CONTINUATION }

enum class PatternType {
    DOUBLE_TOP,
    DOUBLE_BOTTOM,
    HEAD_AND_SHOULDERS,
    INVERSE_HEAD_AND_SHOULDERS,
    RISING_WEDGE,
    FALLING_WEDGE,
    FLAG,
    PENNANT,
    RECTANGLE,
    SYMMETRICAL_TRIANGLE,
    ASCENDING_TRIANGLE,
    DESCENDING_TRIANGLE
}

data class PatternCandidate(
    val symbol: String,
    val timeframe: Timeframe,
    val pattern: PatternType,
    val family: PatternFamily,
    val bias: DiscoveryBias,
    val confidence: Double,
    val patternStartMs: Long,
    val patternEndMs: Long,
    val breakoutLevel: Double? = null,
    val supportLevel: Double? = null,
    val resistanceLevel: Double? = null,
    val invalidationLevel: Double? = null,
    val touchesSupport: Int = 0,
    val touchesResistance: Int = 0,
    val breakoutConfirmed: Boolean = false,
    val volumeConfirmed: Boolean = false,
    val detectedAtMs: Long
) {
    init {
        require(symbol.isNotBlank())
        require(confidence in 0.0..1.0)
        require(patternStartMs >= 0)
        require(patternEndMs >= patternStartMs)
        require(detectedAtMs >= patternEndMs)
        require(touchesSupport >= 0)
        require(touchesResistance >= 0)
        listOf(breakoutLevel, supportLevel, resistanceLevel, invalidationLevel)
            .filterNotNull()
            .forEach { require(it > 0.0) }
    }
}

data class DiscoveryMatchKey(
    val symbol: String,
    val signal: DiscoverySignal,
    val timeframe: Timeframe?,
    val qualifier: String?
) {
    init {
        require(symbol.isNotBlank())
        require(qualifier == null || qualifier.isNotBlank())
    }
}

data class DiscoveryMatchState(
    val key: DiscoveryMatchKey,
    val active: Boolean,
    val activeSinceMs: Long?,
    val lastSeenMs: Long
) {
    init {
        require(lastSeenMs >= 0)
        if (active) require(activeSinceMs != null && activeSinceMs <= lastSeenMs)
        if (!active) require(activeSinceMs == null)
    }
}

data class DiscoveryTransition(
    val lifecycle: DiscoveryLifecycle,
    val state: DiscoveryMatchState,
    val activeAgeMs: Long?
)
