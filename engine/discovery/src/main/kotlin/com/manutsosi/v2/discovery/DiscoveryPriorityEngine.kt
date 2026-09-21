package com.manutsosi.v2.discovery

data class DiscoveryPriorityInput(
    val lifecycle: DiscoveryLifecycle,
    val patternConfidence: Double?,
    val mtfAlignmentScore: Double?,
    val breakoutConfirmed: Boolean,
    val volumeConfirmed: Boolean,
    val surgePresent: Boolean
) {
    init {
        require(patternConfidence == null || patternConfidence in 0.0..1.0)
        require(mtfAlignmentScore == null || mtfAlignmentScore in -1.0..1.0)
    }
}

data class DiscoveryPriority(
    val score: Int,
    val reasonCodes: List<String>
) {
    init {
        require(score in 0..100)
        require(reasonCodes.none { it.isBlank() })
    }
}

object DiscoveryPriorityEngine {
    fun evaluate(input: DiscoveryPriorityInput): DiscoveryPriority {
        var score = 0
        val reasons = mutableListOf<String>()

        when (input.lifecycle) {
            DiscoveryLifecycle.ENTERED -> {
                score += 15
                reasons += "NEW_MATCH"
            }
            DiscoveryLifecycle.STILL_ACTIVE -> {
                score += 5
                reasons += "PERSISTING_MATCH"
            }
            DiscoveryLifecycle.LEFT -> reasons += "LEFT_MATCH"
        }

        input.patternConfidence?.let {
            score += (it * 25.0).toInt()
            reasons += "PATTERN_EVIDENCE"
        }

        input.mtfAlignmentScore?.let {
            if (it > 0.0) {
                score += (it * 20.0).toInt()
                reasons += "BULLISH_MTF_ALIGNMENT"
            } else if (it < 0.0) {
                score -= ((-it) * 10.0).toInt()
                reasons += "MTF_CONFLICT_OR_BEARISH"
            }
        }

        if (input.breakoutConfirmed) {
            score += 20
            reasons += "BREAKOUT_CONFIRMED"
        }
        if (input.volumeConfirmed) {
            score += 10
            reasons += "VOLUME_CONFIRMED"
        }
        if (input.surgePresent) {
            score += 10
            reasons += "SURGE_PRESENT"
        }

        return DiscoveryPriority(
            score = score.coerceIn(0, 100),
            reasonCodes = reasons
        )
    }
}
