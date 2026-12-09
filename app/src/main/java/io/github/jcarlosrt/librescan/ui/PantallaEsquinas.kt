package io.github.jcarlosrt.librescan.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.jcarlosrt.librescan.ScanViewModel
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Cómo se dibuja la foto dentro del lienzo: escala y desplazamiento. */
private class Ajuste(val k: Float, val ox: Float, val oy: Float)

private fun calcularAjuste(w: Float, h: Float, iw: Int, ih: Int, margen: Float): Ajuste {
    val k = min((w - margen * 2) / iw, (h - margen * 2) / ih)
    return Ajuste(k, (w - iw * k) / 2f, (h - ih * k) / 2f)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaEsquinas(vm: ScanViewModel) {
    val e = vm.edicion ?: return
    val img = e.imagenCompose
    var arrastrando by remember { mutableIntStateOf(-1) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajusta las esquinas") },
                actions = { TextButton(onClick = { vm.cancelarEdicion() }) { Text("Cancelar") } },
            )
        },
        bottomBar = {
            BottomAppBar {
                TextButton(onClick = { vm.detectarDeNuevo() }) { Text("Detectar") }
                TextButton(onClick = { vm.usarTodaLaFoto() }) { Text("Toda la foto") }
                Spacer(Modifier.weight(1f))
                Button(onClick = { vm.irAFiltro() }, modifier = Modifier.padding(end = 8.dp)) { Text("Siguiente") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(Escritorio)) {
            Text(
                "Arrastra los círculos hasta las esquinas de la hoja",
                color = Color(0xFFB8BEC4),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(e) {
                        val margen = 28.dp.toPx()
                        val radioToque = 48.dp.toPx()
                        detectDragGestures(
                            onDragStart = { pos ->
                                val a = calcularAjuste(size.width.toFloat(), size.height.toFloat(), img.width, img.height, margen)
                                val q = e.esquinas
                                var mejor = -1
                                var distancia = radioToque
                                for (i in 0 until 4) {
                                    val d = hypot(a.ox + q[i * 2] * a.k - pos.x, a.oy + q[i * 2 + 1] * a.k - pos.y)
                                    if (d < distancia) { distancia = d; mejor = i }
                                }
                                arrastrando = mejor
                            },
                            onDragEnd = { arrastrando = -1 },
                            onDragCancel = { arrastrando = -1 },
                            onDrag = { cambio, delta ->
                                val i = arrastrando
                                if (i >= 0) {
                                    cambio.consume()
                                    val a = calcularAjuste(size.width.toFloat(), size.height.toFloat(), img.width, img.height, margen)
                                    val q = e.esquinas.copyOf()
                                    q[i * 2] = (q[i * 2] + delta.x / a.k).coerceIn(0f, img.width.toFloat())
                                    q[i * 2 + 1] = (q[i * 2 + 1] + delta.y / a.k).coerceIn(0f, img.height.toFloat())
                                    e.esquinas = q
                                }
                            },
                        )
                    },
            ) {
                val a = calcularAjuste(size.width, size.height, img.width, img.height, 28.dp.toPx())
                val iw = (img.width * a.k).roundToInt()
                val ih = (img.height * a.k).roundToInt()
                drawImage(
                    image = img,
                    dstOffset = IntOffset(a.ox.roundToInt(), a.oy.roundToInt()),
                    dstSize = IntSize(max(1, iw), max(1, ih)),
                    filterQuality = FilterQuality.Medium,
                )
                val q = e.esquinas
                val puntos = (0 until 4).map { Offset(a.ox + q[it * 2] * a.k, a.oy + q[it * 2 + 1] * a.k) }

                // Oscurece lo que queda fuera de la hoja
                val sombra = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(a.ox, a.oy, a.ox + iw, a.oy + ih))
                    moveTo(puntos[0].x, puntos[0].y)
                    for (i in 1 until 4) lineTo(puntos[i].x, puntos[i].y)
                    close()
                }
                drawPath(sombra, Color(0x73000000))

                val borde = Path().apply {
                    moveTo(puntos[0].x, puntos[0].y)
                    for (i in 1 until 4) lineTo(puntos[i].x, puntos[i].y)
                    close()
                }
                drawPath(borde, Acento, style = Stroke(width = 2.5.dp.toPx()))
                puntos.forEachIndexed { i, p ->
                    val r = if (i == arrastrando) 18.dp.toPx() else 14.dp.toPx()
                    drawCircle(Acento.copy(alpha = 0.25f), r, p)
                    drawCircle(Acento, r, p, style = Stroke(width = 3.dp.toPx()))
                    drawCircle(Color.White, 3.dp.toPx(), p)
                }

                // Lupa: muestra ampliada la zona de la esquina que se arrastra
                val i = arrastrando
                if (i >= 0) {
                    val radio = 60.dp.toPx()
                    val margenLupa = 12.dp.toPx()
                    val cx = if (puntos[i].x < size.width / 2) size.width - radio - margenLupa else radio + margenLupa
                    val centro = Offset(cx, radio + margenLupa)
                    val mitadFuente = min(radio / (a.k * 2.5f), min(img.width, img.height) / 2f - 1f)
                    val lado = max(2, (mitadFuente * 2).roundToInt())
                    val sx = (q[i * 2] - mitadFuente).roundToInt().coerceIn(0, max(0, img.width - lado))
                    val sy = (q[i * 2 + 1] - mitadFuente).roundToInt().coerceIn(0, max(0, img.height - lado))
                    val circulo = Path().apply {
                        addOval(Rect(centro.x - radio, centro.y - radio, centro.x + radio, centro.y + radio))
                    }
                    clipPath(circulo) {
                        drawRect(Color.DarkGray)
                        drawImage(
                            image = img,
                            srcOffset = IntOffset(sx, sy),
                            srcSize = IntSize(lado, lado),
                            dstOffset = IntOffset((centro.x - radio).roundToInt(), (centro.y - radio).roundToInt()),
                            dstSize = IntSize((radio * 2).roundToInt(), (radio * 2).roundToInt()),
                        )
                        val escala = radio * 2 / lado
                        val mira = Offset(
                            centro.x - radio + (q[i * 2] - sx) * escala,
                            centro.y - radio + (q[i * 2 + 1] - sy) * escala,
                        )
                        val brazo = 16.dp.toPx()
                        drawLine(Acento, Offset(mira.x - brazo, mira.y), Offset(mira.x + brazo, mira.y), 2.dp.toPx())
                        drawLine(Acento, Offset(mira.x, mira.y - brazo), Offset(mira.x, mira.y + brazo), 2.dp.toPx())
                    }
                    drawCircle(Color.White, radio, centro, style = Stroke(width = 3.dp.toPx()))
                }
            }
        }
    }
}
