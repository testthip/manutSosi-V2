package com.manutsosi.v2.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.manutsosi.v2.ui.theme.ChartDown
import com.manutsosi.v2.ui.theme.ChartLevel
import com.manutsosi.v2.ui.theme.ChartUp
import com.manutsosi.v2.ui.theme.FrameGray
import com.manutsosi.v2.ui.theme.PanelBlack
import kotlin.math.max
import kotlin.math.min

/**
 * PRESENTATION-only OHLC fixture. This renderer must never calculate READY/WATCH,
 * targets, structure, or any other market decision. Canonical engine data will
 * replace this fixture after the Market Engine parity port.
 */
data class CandleFixture(
    val open: Float,
    val high: Float,
    val low: Float,
    val close: Float,
    val volume: Float
)

private val fixtureCandles = listOf(
    CandleFixture(100f, 104f, 98f, 102f, 30f),
    CandleFixture(102f, 107f, 101f, 106f, 48f),
    CandleFixture(106f, 108f, 103f, 104f, 35f),
    CandleFixture(104f, 110f, 103f, 109f, 60f),
    CandleFixture(109f, 112f, 107f, 108f, 42f),
    CandleFixture(108f, 109f, 103f, 104f, 55f),
    CandleFixture(104f, 106f, 101f, 102f, 44f),
    CandleFixture(102f, 105f, 100f, 104f, 39f),
    CandleFixture(104f, 111f, 103f, 110f, 72f),
    CandleFixture(110f, 114f, 108f, 113f, 68f),
    CandleFixture(113f, 115f, 110f, 111f, 47f),
    CandleFixture(111f, 116f, 110f, 115f, 80f),
    CandleFixture(115f, 118f, 113f, 117f, 74f),
    CandleFixture(117f, 119f, 114f, 115f, 52f),
    CandleFixture(115f, 120f, 114f, 119f, 92f),
    CandleFixture(119f, 121f, 116f, 118f, 61f),
    CandleFixture(118f, 122f, 117f, 121f, 88f),
    CandleFixture(121f, 124f, 119f, 123f, 96f)
)

@Composable
fun ColoredMarketChart(modifier: Modifier = Modifier) {
    val candles = fixtureCandles
    val low = candles.minOf { it.low }
    val high = candles.maxOf { it.high }
    val range = max(1f, high - low)
    val maxVolume = candles.maxOf { it.volume }
    val outlineColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(330.dp)
            .background(PanelBlack)
            .border(1.dp, FrameGray)
            .padding(8.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val chartHeight = size.height * 0.75f
            val volumeTop = size.height * 0.80f
            val volumeHeight = size.height * 0.18f
            val step = size.width / candles.size
            val bodyWidth = max(3f, step * 0.52f)

            // Grid: neutral monochrome. Market data is the only colorful layer.
            val gridColor = Color(0xFF222222)
            for (i in 0..4) {
                val y = chartHeight * i / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
            }
            for (i in 0..4) {
                val x = size.width * i / 4f
                drawLine(gridColor, Offset(x, 0f), Offset(x, chartHeight), 1f)
            }

            fun priceY(price: Float): Float = chartHeight - ((price - low) / range) * chartHeight

            // A neutral reference level in a distinct standard chart color.
            val ref = 112f
            drawLine(
                color = ChartLevel,
                start = Offset(0f, priceY(ref)),
                end = Offset(size.width, priceY(ref)),
                strokeWidth = 1.5f
            )

            candles.forEachIndexed { index, candle ->
                val x = step * index + step / 2f
                val color = if (candle.close >= candle.open) ChartUp else ChartDown
                val highY = priceY(candle.high)
                val lowY = priceY(candle.low)
                val openY = priceY(candle.open)
                val closeY = priceY(candle.close)
                val top = min(openY, closeY)
                val bottom = max(openY, closeY)
                val bodyHeight = max(2f, bottom - top)

                drawLine(color, Offset(x, highY), Offset(x, lowY), 2f)
                drawRect(
                    color = color,
                    topLeft = Offset(x - bodyWidth / 2f, top),
                    size = Size(bodyWidth, bodyHeight)
                )

                val normalizedVolume = candle.volume / maxVolume
                drawRect(
                    color = color.copy(alpha = 0.75f),
                    topLeft = Offset(x - bodyWidth / 2f, volumeTop + volumeHeight * (1f - normalizedVolume)),
                    size = Size(bodyWidth, volumeHeight * normalizedVolume)
                )
            }

            drawLine(
                color = outlineColor,
                start = Offset(0f, volumeTop - 8f),
                end = Offset(size.width, volumeTop - 8f),
                strokeWidth = 1f
            )
        }
    }
}
