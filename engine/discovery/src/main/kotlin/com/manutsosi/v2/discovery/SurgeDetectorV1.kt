package com.manutsosi.v2.discovery

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

enum class SurgeDirection { UP, DOWN }

data class VolumeEvidence(
    val rvol: Double?,
    val volumeZ: Double?,
    val confirmed: Boolean
)

data class SurgeCandidate(
    val symbol: String,
    val direction: SurgeDirection,
    val priceChangePct: Double,
    val volume: VolumeEvidence,
    val detectedAtMs: Long
) {
    init {
        require(symbol.isNotBlank())
        require(detectedAtMs >= 0)
    }
}

data class SurgePolicy(
    val version: String = "P3D_SURGE_V1_HEURISTIC",
    val priceLookbackBars: Int = 4,
    val volumeLookbackBars: Int = 20,
    val minAbsolutePriceChangePct: Double = 0.015,
    val minRvol: Double = 1.8,
    val minVolumeZ: Double = 1.5
) {
    init {
        require(version.isNotBlank())
        require(priceLookbackBars >= 1)
        require(volumeLookbackBars >= 3)
        require(minAbsolutePriceChangePct > 0.0)
        require(minRvol > 0.0)
        require(minVolumeZ >= 0.0)
    }
}

object SurgeDetectorV1 {
    fun detect(
        symbol: String,
        bars: List<DiscoveryBar>,
        detectedAtMs: Long,
        policy: SurgePolicy = SurgePolicy()
    ): SurgeCandidate? {
        require(symbol.isNotBlank())
        require(detectedAtMs >= 0)

        val required = maxOf(policy.priceLookbackBars + 1, policy.volumeLookbackBars + 1)
        if (bars.size < required) return null

        val current = bars.last()
        val reference = bars[bars.lastIndex - policy.priceLookbackBars]
        val priceChange = (current.close - reference.close) / reference.close

        val priorVolumes = bars.dropLast(1).takeLast(policy.volumeLookbackBars).map { it.volume }
        val avgVolume = priorVolumes.average()
        val rvol = if (avgVolume > 0.0) current.volume / avgVolume else null
        val variance = priorVolumes.map { (it - avgVolume).pow(2) }.average()
        val sd = sqrt(variance)
        val z = if (sd > 0.0) (current.volume - avgVolume) / sd else null

        val volumeConfirmed =
            (rvol != null && rvol >= policy.minRvol) &&
            (z == null || z >= policy.minVolumeZ)

        if (abs(priceChange) < policy.minAbsolutePriceChangePct) return null
        if (!volumeConfirmed) return null

        return SurgeCandidate(
            symbol = symbol,
            direction = if (priceChange >= 0.0) SurgeDirection.UP else SurgeDirection.DOWN,
            priceChangePct = priceChange,
            volume = VolumeEvidence(rvol = rvol, volumeZ = z, confirmed = true),
            detectedAtMs = detectedAtMs
        )
    }
}
