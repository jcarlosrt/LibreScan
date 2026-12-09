package io.github.jcarlosrt.librescan.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

/** Hoja con sus cuatro esquinas marcadas: la imagen de la pantalla de inicio. */
@Composable
fun HojaIlustracion(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        rotate(-6f) {
            val w = size.width
            val h = size.height
            drawRoundRect(Color(0x33000000), Offset(6f, 14f), Size(w, h), CornerRadius(8f))
            drawRoundRect(Color.White, Offset.Zero, Size(w, h), CornerRadius(8f))
            drawRoundRect(Color(0xFF30343A), Offset(w * 0.12f, h * 0.12f), Size(w * 0.5f, h * 0.04f), CornerRadius(6f))
            val anchos = listOf(0.76f, 0.6f, 0.7f, 0.5f, 0.72f, 0.4f)
            anchos.forEachIndexed { i, a ->
                drawRoundRect(
                    Color(0xFFC9CCD0),
                    Offset(w * 0.12f, h * (0.24f + i * 0.1f)),
                    Size(w * a, h * 0.025f),
                    CornerRadius(4f),
                )
            }
            val r = w * 0.085f
            listOf(Offset.Zero, Offset(w, 0f), Offset(w, h), Offset(0f, h)).forEach { p ->
                drawCircle(Acento.copy(alpha = 0.18f), r, p)
                drawCircle(Acento, r, p, style = Stroke(width = r * 0.28f))
            }
        }
    }
}
