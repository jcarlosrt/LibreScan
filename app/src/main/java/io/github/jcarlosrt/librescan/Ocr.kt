package io.github.jcarlosrt.librescan

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

/** OCR sin conexión con Tesseract (español + inglés). Nada sale del teléfono. */
class Ocr(ctx: Context) : AutoCloseable {

    private val api = TessBaseAPI()

    init {
        val base = File(ctx.filesDir, "tesseract")
        val tessdata = File(base, "tessdata")
        tessdata.mkdirs()
        for (idioma in IDIOMAS) {
            val destino = File(tessdata, "$idioma.traineddata")
            if (destino.exists() && destino.length() > 0) continue
            try {
                ctx.assets.open("tessdata/$idioma.traineddata").use { entrada ->
                    destino.outputStream().use { salida -> entrada.copyTo(salida) }
                }
            } catch (e: Exception) {
                destino.delete()
                throw IllegalStateException("Faltan los datos de OCR ($idioma). Vuelve a compilar la app con conexión.", e)
            }
        }
        if (!api.init(base.absolutePath, IDIOMAS.joinToString("+"))) {
            api.recycle()
            throw IllegalStateException("No se pudo iniciar el OCR")
        }
    }

    fun leer(imagen: Bitmap): String {
        api.setImage(imagen)
        return api.getUTF8Text()?.trim().orEmpty()
    }

    override fun close() {
        api.recycle()
    }

    companion object {
        val IDIOMAS = listOf("spa", "eng")
    }
}
