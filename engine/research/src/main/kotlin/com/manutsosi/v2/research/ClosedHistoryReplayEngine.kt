package com.manutsosi.v2.research

data class ResearchBar(
    val closeTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closed: Boolean = true
) {
    init {
        require(closeTimeMs >= 0L)
        require(open > 0.0 && high > 0.0 && low > 0.0 && close > 0.0)
        require(high >= maxOf(open, close, low))
        require(low <= minOf(open, close, high))
        require(volume >= 0.0)
        require(closed) { "Research replay accepts closed bars only" }
    }
}

data class ReplayStep<T>(
    val index: Int,
    val throughMs: Long,
    val output: T
)

object ClosedHistoryReplayEngine {
    /**
     * The evaluator receives only the immutable prefix ending at the current bar.
     * Future bars are not supplied through this API.
     */
    fun <T> run(
        bars: List<ResearchBar>,
        minimumHistory: Int,
        evaluator: (List<ResearchBar>) -> T
    ): List<ReplayStep<T>> {
        require(minimumHistory >= 1)
        require(bars.zipWithNext().all { (a, b) -> a.closeTimeMs < b.closeTimeMs })
        if (bars.size < minimumHistory) return emptyList()

        return (minimumHistory - 1 until bars.size).map { index ->
            val visible = bars.subList(0, index + 1).toList()
            ReplayStep(
                index = index,
                throughMs = bars[index].closeTimeMs,
                output = evaluator(visible)
            )
        }
    }
}
