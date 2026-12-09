package io.github.jcarlosrt.librescan

import java.io.OutputStream
import java.util.Locale
import kotlin.math.min

/**
 * Escritor de PDF mínimo que incrusta cada página como JPEG (DCTDecode).
 * Los PDF quedan livianos y no depende de ninguna librería.
 */
object PdfJpeg {

    class Pagina(
        val jpeg: ByteArray,
        val pixelesAncho: Int,
        val pixelesAlto: Int,
        /** Tamaño de la hoja en puntos (1/72 de pulgada). */
        val puntosAncho: Float,
        val puntosAlto: Float,
    )

    fun escribir(out: OutputStream, paginas: List<Pagina>) {
        var pos = 0L
        fun wb(b: ByteArray) { out.write(b); pos += b.size }
        fun w(s: String) = wb(s.toByteArray(Charsets.ISO_8859_1))

        val n = paginas.size
        val total = 2 + 3 * n
        val offsets = LongArray(total + 1)

        w("%PDF-1.4\n%âãÏÓ\n")
        offsets[1] = pos
        w("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        offsets[2] = pos
        val hijos = (0 until n).joinToString(" ") { "${3 + 3 * it} 0 R" }
        w("2 0 obj\n<< /Type /Pages /Count $n /Kids [$hijos] >>\nendobj\n")

        paginas.forEachIndexed { i, p ->
            val objPagina = 3 + 3 * i
            val objContenido = objPagina + 1
            val objImagen = objPagina + 2
            val k = min(p.puntosAncho / p.pixelesAncho, p.puntosAlto / p.pixelesAlto)
            val dw = p.pixelesAncho * k
            val dh = p.pixelesAlto * k
            val dx = (p.puntosAncho - dw) / 2f
            val dy = (p.puntosAlto - dh) / 2f

            offsets[objPagina] = pos
            w(
                "$objPagina 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${f(p.puntosAncho)} ${f(p.puntosAlto)}] " +
                    "/Resources << /XObject << /Im$i $objImagen 0 R >> >> /Contents $objContenido 0 R >>\nendobj\n"
            )

            val contenido = "q ${f(dw)} 0 0 ${f(dh)} ${f(dx)} ${f(dy)} cm /Im$i Do Q\n".toByteArray(Charsets.ISO_8859_1)
            offsets[objContenido] = pos
            w("$objContenido 0 obj\n<< /Length ${contenido.size} >>\nstream\n")
            wb(contenido)
            w("\nendstream\nendobj\n")

            offsets[objImagen] = pos
            w(
                "$objImagen 0 obj\n<< /Type /XObject /Subtype /Image /Width ${p.pixelesAncho} /Height ${p.pixelesAlto} " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${p.jpeg.size} >>\nstream\n"
            )
            wb(p.jpeg)
            w("\nendstream\nendobj\n")
        }

        val inicioXref = pos
        w("xref\n0 ${total + 1}\n0000000000 65535 f \n")
        for (i in 1..total) w(String.format(Locale.US, "%010d 00000 n \n", offsets[i]))
        w("trailer\n<< /Size ${total + 1} /Root 1 0 R >>\nstartxref\n$inicioXref\n%%EOF\n")
        out.flush()
    }

    private fun f(v: Float) = String.format(Locale.US, "%.2f", v)
}
