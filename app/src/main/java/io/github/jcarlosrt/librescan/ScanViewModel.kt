package io.github.jcarlosrt.librescan

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

enum class Pantalla { INICIO, ESQUINAS, FILTRO, TEXTO, ACERCA }

enum class Formato(val etiqueta: String) { PDF("PDF"), JPG("Imágenes JPG") }

enum class TamanoHoja(val etiqueta: String, val ancho: Float, val alto: Float) {
    AJUSTAR("Igual a la foto", 595f, 0f),
    A4("A4", 595.3f, 841.9f),
    CARTA("Carta", 612f, 792f),
    OFICIO("Oficio", 612f, 936f),
}

/** Una página ya guardada. */
class Pagina(
    val id: Long,
    val fuente: File,
    val esquinas: FloatArray,
    val rotacion: Int,
    val filtro: Filtro,
    val intensidad: Int,
    val salida: File,
    val miniatura: ImageBitmap,
)

/** La página que se está editando (esquinas y filtro). */
class Edicion(
    val id: Long?,
    val fuente: File,
    val imagen: Bitmap,
    esquinas: FloatArray,
    rotacion: Int = 0,
    filtro: Filtro = Filtro.MEJORADO,
    intensidad: Int = 50,
) {
    val imagenCompose: ImageBitmap = imagen.asImageBitmap()
    var esquinas by mutableStateOf(esquinas)
    var rotacion by mutableIntStateOf(rotacion)
    var filtro by mutableStateOf(filtro)
    var intensidad by mutableIntStateOf(intensidad)
    var vista by mutableStateOf<ImageBitmap?>(null)
    var procesando by mutableStateOf(false)
    internal var enderezada: Bitmap? = null
}

class Aviso(val texto: String, val deshacer: Boolean = false)

class ScanViewModel(app: Application) : AndroidViewModel(app) {

    val paginas = mutableStateListOf<Pagina>()
    var pantalla by mutableStateOf(Pantalla.INICIO)
    var edicion by mutableStateOf<Edicion?>(null)
    var ocupado by mutableStateOf<String?>(null)
    var aviso by mutableStateOf<Aviso?>(null)

    var textoOcr by mutableStateOf("")
    var progresoOcr by mutableStateOf<String?>(null)
    private var trabajoOcr: Job? = null

    private var trabajoVista: Job? = null
    private var ultimaBorrada: Pair<Int, Pagina>? = null
    private var contador = System.currentTimeMillis()
    private val carpeta = File(app.cacheDir, "paginas").apply {
        deleteRecursively()
        mkdirs()
    }
    private val ctx get() = getApplication<Application>()

    // ---------- Importar ----------

    fun importar(uris: List<Uri>) {
        if (uris.isEmpty() || ocupado != null) return
        viewModelScope.launch {
            ocupado = if (uris.size > 1) "Procesando ${uris.size} fotos…" else "Procesando foto…"
            try {
                if (uris.size == 1) {
                    edicion = withContext(Dispatchers.Default) { nuevaEdicion(uris[0]) }
                    pantalla = Pantalla.ESQUINAS
                } else {
                    var fallidas = 0
                    for (u in uris) {
                        val p = try {
                            withContext(Dispatchers.Default) {
                                val e = nuevaEdicion(u)
                                e.enderezada = ImageOps.enderezar(e.imagen, e.esquinas)
                                guardarEdicion(e)
                            }
                        } catch (t: Throwable) {
                            null
                        }
                        if (p == null) fallidas++ else paginas.add(p)
                    }
                    if (fallidas > 0) aviso = Aviso("No se pudieron abrir $fallidas imágenes")
                }
            } catch (t: Throwable) {
                aviso = Aviso("No se pudo abrir la imagen")
            } finally {
                ocupado = null
            }
        }
    }

    private fun nuevaEdicion(uri: Uri): Edicion {
        val bmp = ImageOps.cargar(ctx, uri)
        val fuente = File(carpeta, "fuente_${contador++}.jpg")
        ImageOps.guardarJpeg(bmp, fuente, 92)
        return Edicion(null, fuente, bmp, ImageOps.detectar(bmp))
    }

    // ---------- Edición ----------

    fun editar(p: Pagina) {
        if (ocupado != null) return
        viewModelScope.launch {
            ocupado = "Abriendo…"
            try {
                val bmp = withContext(Dispatchers.Default) { BitmapFactory.decodeFile(p.fuente.absolutePath) }
                if (bmp != null) {
                    edicion = Edicion(p.id, p.fuente, bmp, p.esquinas.copyOf(), p.rotacion, p.filtro, p.intensidad)
                    pantalla = Pantalla.ESQUINAS
                } else {
                    aviso = Aviso("No se pudo abrir la página")
                }
            } finally {
                ocupado = null
            }
        }
    }

    fun detectarDeNuevo() {
        val e = edicion ?: return
        viewModelScope.launch {
            e.esquinas = withContext(Dispatchers.Default) { ImageOps.detectar(e.imagen) }
        }
    }

    fun usarTodaLaFoto() {
        val e = edicion ?: return
        e.esquinas = ImageOps.todaLaImagen(e.imagen)
    }

    fun irAFiltro() {
        val e = edicion ?: return
        e.enderezada = null
        e.vista = null
        pantalla = Pantalla.FILTRO
        actualizarVista()
    }

    fun volverAEsquinas() {
        pantalla = Pantalla.ESQUINAS
    }

    fun girar(grados: Int) {
        val e = edicion ?: return
        e.rotacion = ((e.rotacion + grados) % 360 + 360) % 360
        actualizarVista()
    }

    /** Recalcula la vista previa (a resolución reducida, para que sea rápida). */
    fun actualizarVista() {
        val e = edicion ?: return
        trabajoVista?.cancel()
        trabajoVista = viewModelScope.launch {
            e.procesando = true
            try {
                val vista = withContext(Dispatchers.Default) {
                    val base = e.enderezada ?: ImageOps.enderezar(e.imagen, e.esquinas).also { e.enderezada = it }
                    val chica = ImageOps.escalar(base, 1400)
                    ImageOps.rotar(ImageOps.filtrar(chica, e.filtro, e.intensidad), e.rotacion)
                }
                e.vista = vista.asImageBitmap()
            } finally {
                e.procesando = false
            }
        }
    }

    fun cancelarEdicion() {
        edicion = null
        pantalla = Pantalla.INICIO
    }

    fun guardarPagina() {
        val e = edicion ?: return
        if (ocupado != null) return
        viewModelScope.launch {
            ocupado = "Guardando página…"
            try {
                val p = withContext(Dispatchers.Default) {
                    if (e.enderezada == null) e.enderezada = ImageOps.enderezar(e.imagen, e.esquinas)
                    guardarEdicion(e)
                }
                val i = paginas.indexOfFirst { it.id == p.id }
                if (i >= 0) paginas[i] = p else paginas.add(p)
                edicion = null
                pantalla = Pantalla.INICIO
                aviso = Aviso("Página guardada")
            } catch (t: Throwable) {
                aviso = Aviso("No se pudo guardar la página")
            } finally {
                ocupado = null
            }
        }
    }

    private fun guardarEdicion(e: Edicion): Pagina {
        val base = e.enderezada ?: ImageOps.enderezar(e.imagen, e.esquinas)
        val final = ImageOps.rotar(ImageOps.filtrar(base, e.filtro, e.intensidad), e.rotacion)
        val id = e.id ?: contador++
        val salida = File(carpeta, "pagina_${id}_${contador++}.jpg")
        ImageOps.guardarJpeg(final, salida, 92)
        val mini = ImageOps.escalar(final, 360).asImageBitmap()
        return Pagina(id, e.fuente, e.esquinas.copyOf(), e.rotacion, e.filtro, e.intensidad, salida, mini)
    }

    // ---------- Lista ----------

    fun mover(indice: Int, delta: Int) {
        val j = indice + delta
        if (indice !in paginas.indices || j !in paginas.indices) return
        val a = paginas[indice]
        paginas[indice] = paginas[j]
        paginas[j] = a
    }

    fun borrar(indice: Int) {
        if (indice !in paginas.indices) return
        ultimaBorrada = indice to paginas.removeAt(indice)
        aviso = Aviso("Página borrada", deshacer = true)
    }

    fun deshacerBorrado() {
        val (i, p) = ultimaBorrada ?: return
        paginas.add(i.coerceAtMost(paginas.size), p)
        ultimaBorrada = null
    }

    fun borrarTodo() {
        paginas.clear()
        ultimaBorrada = null
    }

    // ---------- Enviar o guardar ----------

    /**
     * Prepara los archivos a enviar en la caché: un PDF, o una imagen JPG por página.
     * Devuelve null si algo falla (y deja un aviso).
     */
    suspend fun prepararArchivos(nombre: String, formato: Formato, tamano: TamanoHoja, calidad: Int): List<File>? {
        ocupado = if (formato == Formato.PDF) "Creando PDF…" else "Preparando imágenes…"
        return try {
            withContext(Dispatchers.IO) {
                val dir = File(ctx.cacheDir, "compartir").apply {
                    deleteRecursively()
                    mkdirs()
                }
                if (formato == Formato.PDF) {
                    val archivo = File(dir, "$nombre.pdf")
                    archivo.outputStream().use { PdfJpeg.escribir(it, paginasPdf(tamano, calidad)) }
                    listOf(archivo)
                } else {
                    val lista = paginas.toList()
                    lista.mapIndexed { i, p ->
                        val bmp = BitmapFactory.decodeFile(p.salida.absolutePath)
                            ?: throw IllegalStateException("Página ilegible")
                        val sufijo = if (lista.size > 1) " - ${i + 1}" else ""
                        val archivo = File(dir, "$nombre$sufijo.jpg")
                        ImageOps.guardarJpeg(bmp, archivo, calidad)
                        archivo
                    }
                }
            }
        } catch (t: Throwable) {
            aviso = Aviso("No se pudo preparar el archivo")
            null
        } finally {
            ocupado = null
        }
    }

    /** Copia un archivo preparado al destino que eligió la persona (teléfono, Drive u otra nube). */
    suspend fun guardarEn(destino: Uri, archivo: File) {
        ocupado = "Guardando…"
        try {
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openOutputStream(destino)?.use { salida ->
                    archivo.inputStream().use { it.copyTo(salida) }
                } ?: throw IllegalStateException("No se pudo escribir")
            }
            aviso = Aviso("Guardado")
        } catch (t: Throwable) {
            aviso = Aviso("No se pudo guardar")
        } finally {
            ocupado = null
        }
    }

    /** Guarda varias imágenes dentro de una carpeta elegida con el selector de Android. */
    suspend fun guardarEnCarpeta(carpeta: Uri, archivos: List<File>) {
        ocupado = "Guardando…"
        try {
            withContext(Dispatchers.IO) {
                val raiz = DocumentsContract.buildDocumentUriUsingTree(carpeta, DocumentsContract.getTreeDocumentId(carpeta))
                for (archivo in archivos) {
                    val tipo = if (archivo.name.endsWith(".pdf")) "application/pdf" else "image/jpeg"
                    val nuevo = DocumentsContract.createDocument(ctx.contentResolver, raiz, tipo, archivo.name)
                        ?: throw IllegalStateException("No se pudo crear ${archivo.name}")
                    ctx.contentResolver.openOutputStream(nuevo)?.use { salida ->
                        archivo.inputStream().use { it.copyTo(salida) }
                    }
                }
            }
            aviso = Aviso(if (archivos.size == 1) "Guardado" else "${archivos.size} imágenes guardadas")
        } catch (t: Throwable) {
            aviso = Aviso("No se pudo guardar")
        } finally {
            ocupado = null
        }
    }

    private fun paginasPdf(tamano: TamanoHoja, calidad: Int): List<PdfJpeg.Pagina> =
        paginas.toList().map { p ->
            val bmp = BitmapFactory.decodeFile(p.salida.absolutePath)
                ?: throw IllegalStateException("Página ilegible")
            val bytes = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, calidad, it) }.toByteArray()
            val horizontal = bmp.width > bmp.height
            var ancho: Float
            var alto: Float
            if (tamano == TamanoHoja.AJUSTAR) {
                ancho = if (horizontal) 842f else 595f
                alto = ancho * bmp.height / bmp.width
            } else {
                ancho = tamano.ancho
                alto = tamano.alto
                if (horizontal) {
                    val t = ancho; ancho = alto; alto = t
                }
            }
            PdfJpeg.Pagina(bytes, bmp.width, bmp.height, ancho, alto)
        }

    // ---------- OCR ----------

    fun leerTexto() {
        pantalla = Pantalla.TEXTO
        if (trabajoOcr?.isActive == true) return
        val lista = paginas.toList()
        if (lista.isEmpty()) return
        textoOcr = ""
        trabajoOcr = viewModelScope.launch {
            try {
                progresoOcr = "Preparando el lector de texto…"
                val resultado = StringBuilder()
                withContext(Dispatchers.Default) {
                    Ocr(ctx).use { ocr ->
                        lista.forEachIndexed { i, p ->
                            withContext(Dispatchers.Main) { progresoOcr = "Leyendo página ${i + 1} de ${lista.size}…" }
                            val bmp = BitmapFactory.decodeFile(p.salida.absolutePath) ?: return@forEachIndexed
                            val texto = ocr.leer(bmp)
                            if (lista.size > 1) resultado.append("--- Página ${i + 1} ---\n")
                            resultado.append(texto).append("\n\n")
                            val parcial = resultado.toString()
                            withContext(Dispatchers.Main) { textoOcr = parcial }
                        }
                    }
                }
                textoOcr = resultado.toString().trim()
                progresoOcr = null
            } catch (t: Throwable) {
                progresoOcr = t.message ?: "No se pudo leer el texto"
            }
        }
    }

    fun abrirAcerca() {
        pantalla = Pantalla.ACERCA
    }

    fun atras() {
        when (pantalla) {
            Pantalla.FILTRO -> volverAEsquinas()
            Pantalla.ESQUINAS -> cancelarEdicion()
            Pantalla.TEXTO, Pantalla.ACERCA -> pantalla = Pantalla.INICIO
            Pantalla.INICIO -> Unit
        }
    }
}
