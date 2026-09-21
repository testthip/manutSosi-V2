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
 * Presentation-only OHLC renderer. It receives caller-supplied market data and must
 * never calculate READY/WATCH, targets, structure, or target feasibility.
 */
data class ChartCandle(
    val open: Float,
    val high: Float,
    val low: Float,
    val close: Float,
    val volume: Float
) {
    init {
        require(high >= low)
        require(open in low..high)
        require(close in low..high)
        require(volume >= 0f)
    }
}

@Composable
fun ColoredMarketChart(
    candles: List<ChartCandle>,
    modifier: Modifier = Modifier
) {
    if (candles.isEmpty()) return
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
