package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Vector geometric Cardora emblem (stacked isometric card layers forming a clean hexagon)
 * used in the My Cards top bar and compact wallet card footer.
 */
@Composable
fun CardoraBrandMark(
    size: Dp = 24.dp,
    topColor: Color = Color(0xFF79ADFF),
    bottomColor: Color = Color(0xFF2563EB),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Top isometric diamond card layer
        val topDiamond = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.30f)
            lineTo(w * 0.50f, h * 0.54f)
            lineTo(w * 0.10f, h * 0.30f)
            close()
        }
        drawPath(path = topDiamond, color = topColor)

        // Middle stacked fold ribbon
        val midFold = Path().apply {
            moveTo(w * 0.10f, h * 0.44f)
            lineTo(w * 0.50f, h * 0.68f)
            lineTo(w * 0.90f, h * 0.44f)
            lineTo(w * 0.90f, h * 0.58f)
            lineTo(w * 0.50f, h * 0.82f)
            lineTo(w * 0.10f, h * 0.58f)
            close()
        }
        drawPath(path = midFold, color = bottomColor.copy(alpha = 0.92f))

        // Lower wallet base fold
        val bottomFold = Path().apply {
            moveTo(w * 0.10f, h * 0.64f)
            lineTo(w * 0.50f, h * 0.88f)
            lineTo(w * 0.90f, h * 0.64f)
            lineTo(w * 0.90f, h * 0.72f)
            lineTo(w * 0.50f, h * 0.96f)
            lineTo(w * 0.10f, h * 0.72f)
            close()
        }
        drawPath(path = bottomFold, color = bottomColor)
    }
}
