package io.github.jcarlosrt.librescan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class Filtro(val etiqueta: String) {
    ORIGINAL("Original"),
    MEJORADO("Mejorado"),
    GRISES("Grises"),
    BN("Blanco y negro"),
}

/**
 * Todo el procesamiento de imagen de LibreScan, sin librerías externas:
 * detección de la hoja, corrección de perspectiva y filtros de documento.
 *
 * Las esquinas se representan como FloatArray(8): x0,y0 (arriba-izq), x1,y1 (arriba-der),
 * x2,y2 (abajo-der), x3,y3 (abajo-izq), en píxeles de la imagen fuente.
 */
object ImageOps {

    /** Carga una imagen desde un Uri, respetando la orientación EXIF y limitando su tamaño. */
    fun cargar(ctx: Context, uri: Uri, maxLado: Int = 2400): Bitmap {
        val cr = ctx.contentResolver
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
        var muestra = 1
        while (max(limites.outWidth, limites.outHeight) / (muestra * 2) >= maxLado) muestra *= 2
        val opciones = BitmapFactory.Options().apply {
            inSampleSize = muestra
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) }
            ?: throw IllegalArgumentException("No se pudo leer la imagen")
        val orientacion = try {
            cr.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val grados = when (orientacion) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        if (grados != 0) bmp = rotar(bmp, grados)
        val k = maxLado.toFloat() / max(bmp.width, bmp.height)
        if (k < 1f) {
            bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * k).roundToInt(), (bmp.height * k).roundToInt(), true)
        }
        return bmp
    }

    fun rotar(b: Bitmap, grados: Int): Bitmap {
        if (grados % 360 == 0) return b
        val m = Matrix().apply { postRotate(grados.toFloat()) }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }

    fun escalar(b: Bitmap, maxLado: Int): Bitmap {
        val k = maxLado.toFloat() / max(b.width, b.height)
        if (k >= 1f) return b
        return Bitmap.createScaledBitmap(b, max(1, (b.width * k).roundToInt()), max(1, (b.height * k).roundToInt()), true)
    }

    fun guardarJpeg(b: Bitmap, archivo: File, calidad: Int = 90) {
        archivo.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, calidad, it) }
    }

    fun todaLaImagen(b: Bitmap): FloatArray {
        val w = b.width.toFloat()
        val h = b.height.toFloat()
        return floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
    }

    private fun lum(c: Int): Float =
        0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)

    private fun cajaBlur(g: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val t = FloatArray(g.size)
        for (y in 0 until h) for (x in 0 until w) {
            var suma = 0f
            var n = 0
            for (dy in -r..r) for (dx in -r..r) {
                val yy = y + dy
                val xx = x + dx
                if (yy in 0 until h && xx in 0 until w) {
                    suma += g[yy * w + xx]; n++
                }
            }
            t[y * w + x] = suma / n
        }
        return t
    }

    private fun maxFiltro(g: FloatArray, w: Int, h: Int): FloatArray {
        val t = FloatArray(g.size)
        for (y in 0 until h) for (x in 0 until w) {
            var m = 0f
            for (dy in -1..1) for (dx in -1..1) {
                val yy = y + dy
                val xx = x + dx
                if (yy in 0 until h && xx in 0 until w) m = max(m, g[yy * w + xx])
            }
            t[y * w + x] = m
        }
        return t
    }

    /**
     * Busca la hoja: la región clara más grande (umbral de Otsu) y sus 4 puntos extremos.
     * Funciona mejor con la hoja sobre un fondo más oscuro. Si no encuentra nada razonable,
     * devuelve un rectángulo con un pequeño margen.
     */
    fun detectar(src: Bitmap): FloatArray {
        val ancho = src.width
        val alto = src.height
        val k = 320f / max(ancho, alto)
        val w = max(8, (ancho * k).roundToInt())
        val h = max(8, (alto * k).roundToInt())
        val peq = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h)
        peq.getPixels(px, 0, w, 0, 0, w, h)
        val n = w * h
        var g = FloatArray(n) { lum(px[it]) }
        repeat(2) { g = cajaBlur(g, w, h, 2) }

        val hist = IntArray(256)
        for (v in g) hist[min(255, v.toInt())]++
        var suma = 0.0
        for (i in 0..255) suma += i * hist[i].toDouble()
        var sB = 0.0
        var wB = 0
        var mejor = 0.0
        var umbral = 128
        for (i in 0..255) {
            wB += hist[i]
            if (wB == 0) continue
            val wF = n - wB
            if (wF == 0) break
            sB += i * hist[i].toDouble()
            val mB = sB / wB
            val mF = (suma - sB) / wF
            val v = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (v > mejor) { mejor = v; umbral = i }
        }
        val th = umbral.toFloat()

        val etiqueta = IntArray(n)
        val pila = IntArray(n)
        var mejorEtiqueta = 0
        var mejorTam = 0
        var actual = 0
        for (i in 0 until n) {
            if (etiqueta[i] != 0 || g[i] <= th) continue
            actual++
            var sp = 0
            var cuenta = 0
            pila[sp++] = i
            etiqueta[i] = actual
            while (sp > 0) {
                val j = pila[--sp]
                cuenta++
                val y = j / w
                val x = j % w
                if (x > 0 && etiqueta[j - 1] == 0 && g[j - 1] > th) { etiqueta[j - 1] = actual; pila[sp++] = j - 1 }
                if (x < w - 1 && etiqueta[j + 1] == 0 && g[j + 1] > th) { etiqueta[j + 1] = actual; pila[sp++] = j + 1 }
                if (y > 0 && etiqueta[j - w] == 0 && g[j - w] > th) { etiqueta[j - w] = actual; pila[sp++] = j - w }
                if (y < h - 1 && etiqueta[j + w] == 0 && g[j + w] > th) { etiqueta[j + w] = actual; pila[sp++] = j + w }
            }
            if (cuenta > mejorTam) { mejorTam = cuenta; mejorEtiqueta = actual }
        }

        val respaldo = floatArrayOf(
            ancho * 0.06f, alto * 0.06f, ancho * 0.94f, alto * 0.06f,
            ancho * 0.94f, alto * 0.94f, ancho * 0.06f, alto * 0.94f,
        )
        if (mejorTam < n * 0.12f || mejorTam > n * 0.97f) return respaldo

        // Extremos: arriba-izq = min(x+y), abajo-der = max(x+y), arriba-der = max(x-y), abajo-izq = min(x-y)
        var tl = intArrayOf(0, 0); var tlV = Int.MAX_VALUE
        var br = intArrayOf(0, 0); var brV = Int.MIN_VALUE
        var tr = intArrayOf(0, 0); var trV = Int.MIN_VALUE
        var bl = intArrayOf(0, 0); var blV = Int.MAX_VALUE
        for (i in 0 until n) {
            if (etiqueta[i] != mejorEtiqueta) continue
            val y = i / w
            val x = i % w
            val a = x + y
            val b = x - y
            if (a < tlV) { tlV = a; tl = intArrayOf(x, y) }
            if (a > brV) { brV = a; br = intArrayOf(x, y) }
            if (b > trV) { trV = b; tr = intArrayOf(x, y) }
            if (b < blV) { blV = b; bl = intArrayOf(x, y) }
        }
        val q = FloatArray(8)
        listOf(tl, tr, br, bl).forEachIndexed { i, p ->
            q[i * 2] = (p[0] + 0.5f) / k
            q[i * 2 + 1] = (p[1] + 0.5f) / k
        }
        return if (areaQuad(q) < ancho * alto * 0.1f) respaldo else q
    }

    private fun areaQuad(q: FloatArray): Float {
        var a = 0f
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            a += q[i * 2] * q[j * 2 + 1] - q[j * 2] * q[i * 2 + 1]
        }
        return abs(a) / 2f
    }

    /** Corrige la perspectiva: lleva el cuadrilátero q a un rectángulo. */
    fun enderezar(src: Bitmap, q: FloatArray, maxLado: Int = 2400): Bitmap {
        fun d(a: Int, b: Int): Float = hypot(q[a * 2] - q[b * 2], q[a * 2 + 1] - q[b * 2 + 1])
        var ow = max(d(0, 1), d(3, 2))
        var oh = max(d(0, 3), d(1, 2))
        val k = min(1f, maxLado / max(ow, oh))
        ow = max(2f, ow * k)
        oh = max(2f, oh * k)
        val salidaW = ow.roundToInt()
        val salidaH = oh.roundToInt()
        val destino = floatArrayOf(
            0f, 0f, salidaW.toFloat(), 0f,
            salidaW.toFloat(), salidaH.toFloat(), 0f, salidaH.toFloat(),
        )
        val m = Matrix()
        m.setPolyToPoly(q, 0, destino, 0, 4)
        val out = Bitmap.createBitmap(salidaW, salidaH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        c.drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    private fun canal(v: Int, fondo: Float): Int {
        var t = v / fondo
        t = ((t - 0.12f) / 0.82f).coerceIn(0f, 1f)
        return (255f * t.pow(1.25f)).toInt().coerceIn(0, 255)
    }

    /**
     * Filtros de documento. Primero estima el "color del papel" en cada zona (máximo local
     * suavizado) y divide por él: así desaparecen sombras y el papel queda blanco.
     * [intensidad] 0..100 controla el contraste (Grises) o cuánto se ennegrece (B/N).
     */
    fun filtrar(b: Bitmap, f: Filtro, intensidad: Int): Bitmap {
        if (f == Filtro.ORIGINAL) return b.copy(Bitmap.Config.ARGB_8888, false)
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val bloque = max(8, min(w, h) / 90)
        val bw = (w + bloque - 1) / bloque
        val bh = (h + bloque - 1) / bloque
        var bg = FloatArray(bw * bh)
        for (y in 0 until h) for (x in 0 until w) {
            val g = lum(px[y * w + x])
            val k = (y / bloque) * bw + x / bloque
            if (g > bg[k]) bg[k] = g
        }
        repeat(3) { bg = maxFiltro(bg, bw, bh) }
        repeat(2) { bg = cajaBlur(bg, bw, bh, 2) }

        val a = intensidad / 100f
        val umbralBN = 0.62f + a * 0.3f
        val bajo = 0.18f + a * 0.25f
        for (y in 0 until h) {
            val fy = (y.toFloat() / bloque - 0.5f).coerceIn(0f, max(0f, bh - 1.001f))
            val y0 = fy.toInt()
            val ty = fy - y0
            val y1 = min(y0 + 1, bh - 1)
            for (x in 0 until w) {
                val fx = (x.toFloat() / bloque - 0.5f).coerceIn(0f, max(0f, bw - 1.001f))
                val x0 = fx.toInt()
                val tx = fx - x0
                val x1 = min(x0 + 1, bw - 1)
                val arriba = bg[y0 * bw + x0] * (1 - tx) + bg[y0 * bw + x1] * tx
                val abajo = bg[y1 * bw + x0] * (1 - tx) + bg[y1 * bw + x1] * tx
                val fondo = max(40f, arriba * (1 - ty) + abajo * ty)
                val i = y * w + x
                val c = px[i]
                px[i] = when (f) {
                    Filtro.MEJORADO -> Color.rgb(
                        canal((c shr 16) and 255, fondo),
                        canal((c shr 8) and 255, fondo),
                        canal(c and 255, fondo),
                    )
                    Filtro.GRISES -> {
                        val v = lum(c) / fondo
                        val o = ((v - bajo) / (0.93f - bajo)).coerceIn(0f, 1f)
                        val q = (255f * o.pow(1.2f)).toInt().coerceIn(0, 255)
                        Color.rgb(q, q, q)
                    }
                    else -> if (lum(c) / fondo < umbralBN) Color.BLACK else Color.WHITE
                }
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }
}
