package com.manutsosi.v2.discovery

data class DiscoveryEvidenceSnapshot(
    val signals: Set<DiscoverySignal>,
    val patterns: Set<PatternType>,
    val mtfBias: DiscoveryBias,
    val breakoutConfirmed: Boolean,
    val volumeConfirmed: Boolean
)

data class DiscoveryChanges(
    val addedSignals: Set<DiscoverySignal>,
    val removedSignals: Set<DiscoverySignal>,
    val addedPatterns: Set<PatternType>,
    val removedPatterns: Set<PatternType>,
    val mtfBiasChanged: Boolean,
    val breakoutChanged: Boolean,
    val volumeChanged: Boolean
) {
    val hasChanges: Boolean
        get() = addedSignals.isNotEmpty() ||
            removedSignals.isNotEmpty() ||
            addedPatterns.isNotEmpty() ||
            removedPatterns.isNotEmpty() ||
            mtfBiasChanged ||
            breakoutChanged ||
            volumeChanged
}

object WhatChangedEngine {
    fun compare(
        previous: DiscoveryEvidenceSnapshot?,
        current: DiscoveryEvidenceSnapshot
    ): DiscoveryChanges {
        if (previous == null) {
            return DiscoveryChanges(
                addedSignals = current.signals,
                removedSignals = emptySet(),
                addedPatterns = current.patterns,
                removedPatterns = emptySet(),
                mtfBiasChanged = false,
                breakoutChanged = current.breakoutConfirmed,
                volumeChanged = current.volumeConfirmed
            )
        }

        return DiscoveryChanges(
            addedSignals = current.signals - previous.signals,
            removedSignals = previous.signals - current.signals,
            addedPatterns = current.patterns - previous.patterns,
            removedPatterns = previous.patterns - current.patterns,
            mtfBiasChanged = current.mtfBias != previous.mtfBias,
            breakoutChanged = current.breakoutConfirmed != previous.breakoutConfirmed,
            volumeChanged = current.volumeConfirmed != previous.volumeConfirmed
        )
    }
}
