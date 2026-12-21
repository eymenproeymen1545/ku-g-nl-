package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.PaperType
import com.example.ui.theme.PaperBlankWhite
import com.example.ui.theme.PaperDottedWarm
import com.example.ui.theme.PaperGridIvory
import com.example.ui.theme.PaperLineColor
import com.example.ui.theme.PaperLinedCream
import com.example.ui.theme.PaperMarginRed
import com.example.ui.theme.PaperVintageAged
import com.example.ui.theme.PaperVintageBorder

@Composable
fun PhysicalPaperBackground(
    paperType: PaperType,
    modifier: Modifier = Modifier
) {
    val baseColor = when (paperType) {
        PaperType.LINED -> PaperLinedCream
        PaperType.GRID -> PaperGridIvory
        PaperType.DOTTED -> PaperDottedWarm
        PaperType.BLANK -> PaperBlankWhite
        PaperType.VINTAGE -> PaperVintageAged
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Base paper fill
        drawRect(color = baseColor)

        // Subtle vintage vignette and aged fibers for VINTAGE paper
        if (paperType == PaperType.VINTAGE) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        PaperVintageBorder.copy(alpha = 0.28f)
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = maxOf(size.width, size.height) * 0.78f
                )
            )
            // Soft horizontal warm grain lines
            val step = 28.dp.toPx()
            var y = 64.dp.toPx()
            while (y < size.height - 24.dp.toPx()) {
                drawLine(
                    color = PaperVintageBorder.copy(alpha = 0.35f),
                    start = Offset(24.dp.toPx(), y),
                    end = Offset(size.width - 18.dp.toPx(), y),
                    strokeWidth = 0.9.dp.toPx()
                )
                y += step
            }
        }

        // Paper ruling patterns
        when (paperType) {
            PaperType.LINED -> {
                val lineSpacing = 28.dp.toPx()
                var y = 64.dp.toPx()
                while (y < size.height - 20.dp.toPx()) {
                    drawLine(
                        color = PaperLineColor.copy(alpha = 0.72f),
                        start = Offset(16.dp.toPx(), y),
                        end = Offset(size.width - 14.dp.toPx(), y),
                        strokeWidth = 1.dp.toPx()
                    )
                    y += lineSpacing
                }
                // Classic red left margin line
                drawLine(
                    color = PaperMarginRed.copy(alpha = 0.65f),
                    start = Offset(34.dp.toPx(), 0f),
                    end = Offset(34.dp.toPx(), size.height),
                    strokeWidth = 1.2.dp.toPx()
                )
            }

            PaperType.GRID -> {
                val cell = 22.dp.toPx()
                val gridColor = PaperLineColor.copy(alpha = 0.55f)
                var x = 20.dp.toPx()
                while (x < size.width - 10.dp.toPx()) {
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 12.dp.toPx()),
                        end = Offset(x, size.height - 12.dp.toPx()),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    x += cell
                }
                var y = 16.dp.toPx()
                while (y < size.height - 10.dp.toPx()) {
                    drawLine(
                        color = gridColor,
                        start = Offset(14.dp.toPx(), y),
                        end = Offset(size.width - 12.dp.toPx(), y),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    y += cell
                }
            }

            PaperType.DOTTED -> {
                val step = 22.dp.toPx()
                val dotColor = PaperLineColor.copy(alpha = 0.9f)
                val radius = 1.4.dp.toPx()
                var y = 26.dp.toPx()
                while (y < size.height - 18.dp.toPx()) {
                    var x = 24.dp.toPx()
                    while (x < size.width - 18.dp.toPx()) {
                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = Offset(x, y)
                        )
                        x += step
                    }
                    y += step
                }
            }

            PaperType.BLANK, PaperType.VINTAGE -> Unit
        }

        // Realistic book spine shadow along left edge
        val spineWidth = 22.dp.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF3E2716).copy(alpha = 0.28f),
                    Color(0xFF5A3722).copy(alpha = 0.11f),
                    Color.Transparent
                ),
                startX = 0f,
                endX = spineWidth
            ),
            topLeft = Offset.Zero,
            size = Size(spineWidth, size.height)
        )

        // Stacked page edge lines along right border
        val edgeWidth = 6.dp.toPx()
        val rightStart = size.width - edgeWidth
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFF9B8870).copy(alpha = 0.25f)
                ),
                startX = rightStart,
                endX = size.width
            ),
            topLeft = Offset(rightStart, 0f),
            size = Size(edgeWidth, size.height)
        )
        for (i in 1..3) {
            val lineX = size.width - (i * 2.dp.toPx())
            drawLine(
                color = Color(0xFFA39077).copy(alpha = 0.4f),
                start = Offset(lineX, 4.dp.toPx()),
                end = Offset(lineX, size.height - 4.dp.toPx()),
                strokeWidth = 0.6.dp.toPx()
            )
        }
    }
}
