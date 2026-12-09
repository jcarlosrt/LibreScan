package io.github.jcarlosrt.librescan.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.jcarlosrt.librescan.ScanViewModel
import io.github.jcarlosrt.librescan.TamanoHoja
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaInicio(vm: ScanViewModel) {
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var fotoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var mostrarPdf by rememberSaveable { mutableStateOf(false) }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = fotoUri
        if (ok && u != null) vm.importar(listOf(u))
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        vm.importar(uris)
    }

    fun tomarFoto() {
        val dir = File(ctx.cacheDir, "camara").apply { mkdirs() }
        val archivo = File(dir, "foto_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", archivo)
        fotoUri = uri
        try {
            camara.launch(uri)
        } catch (e: ActivityNotFoundException) {
            vm.aviso = io.github.jcarlosrt.librescan.Aviso("No se encontró una app de cámara")
        }
    }

    fun abrirGaleria() {
        galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    LaunchedEffect(vm.aviso) {
        val a = vm.aviso ?: return@LaunchedEffect
        vm.aviso = null
        val r = snackbar.showSnackbar(
            message = a.texto,
            actionLabel = if (a.deshacer) "Deshacer" else null,
            duration = SnackbarDuration.Short,
        )
        if (r == SnackbarResult.ActionPerformed) vm.deshacerBorrado()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LibreScan", fontWeight = FontWeight.Bold) },
                actions = {
                    val n = vm.paginas.size
                    Text(
                        if (n == 1) "1 página" else "$n páginas",
                        modifier = Modifier.padding(end = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            BottomAppBar {
                OutlinedButton(
                    onClick = { vm.leerTexto() },
                    enabled = vm.paginas.isNotEmpty(),
                    modifier = Modifier.weight(1f).padding(start = 8.dp, end = 6.dp),
                ) { Text("Texto (OCR)") }
                Button(
                    onClick = { mostrarPdf = true },
                    enabled = vm.paginas.isNotEmpty(),
                    modifier = Modifier.weight(1f).padding(start = 6.dp, end = 8.dp),
                ) { Text("Crear PDF") }
            }
        },
    ) { pad ->
        if (vm.paginas.isEmpty()) {
            Vacio(Modifier.padding(pad), onFoto = ::tomarFoto, onGaleria = ::abrirGaleria)
        } else {
            Column(Modifier.padding(pad).fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(onClick = ::tomarFoto, modifier = Modifier.weight(1f)) { Text("+ Tomar foto") }
                    OutlinedButton(onClick = ::abrirGaleria, modifier = Modifier.weight(1f)) { Text("+ Galería") }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(vm.paginas, key = { _, p -> p.id }) { i, p ->
                        Card {
                            Column(Modifier.padding(8.dp)) {
                                Image(
                                    bitmap = p.miniatura,
                                    contentDescription = "Página ${i + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(3f / 4f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.background)
                                        .clickable { vm.editar(p) },
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${i + 1}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { vm.mover(i, -1) }, enabled = i > 0) { Text("←", fontSize = 18.sp) }
                                    TextButton(onClick = { vm.mover(i, 1) }, enabled = i < vm.paginas.size - 1) { Text("→", fontSize = 18.sp) }
                                }
                                Row {
                                    TextButton(onClick = { vm.editar(p) }, modifier = Modifier.weight(1f)) { Text("Editar") }
                                    TextButton(onClick = { vm.borrar(i) }, modifier = Modifier.weight(1f)) { Text("Borrar") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (mostrarPdf) DialogoPdf(vm, ctx) { mostrarPdf = false }
}

@Composable
private fun Vacio(modifier: Modifier, onFoto: () -> Unit, onGaleria: () -> Unit) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HojaIlustracion(Modifier.width(150.dp).aspectRatio(3f / 4f))
        Spacer(Modifier.height(32.dp))
        Text(
            "Fotografía la hoja y llévatela en PDF",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Ajusta las esquinas con el dedo, elige color, grises o blanco y negro, y extrae el texto. Sin anuncios y sin conexión.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onFoto, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Tomar foto", fontSize = 17.sp) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onGaleria, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Desde galería", fontSize = 17.sp) }
    }
}

@Composable
private fun DialogoPdf(vm: ScanViewModel, ctx: Context, cerrar: () -> Unit) {
    val scope = rememberCoroutineScope()
    var nombre by rememberSaveable { mutableStateOf(nombrePorDefecto()) }
    var tamano by rememberSaveable { mutableStateOf(TamanoHoja.AJUSTAR) }
    var calidad by rememberSaveable { mutableStateOf(85) }
    val nombreLimpio = nombre.trim().replace(Regex("[^\\p{L}\\p{N} ._-]"), "").ifBlank { nombrePorDefecto() }

    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch { if (vm.escribirPdf(uri, tamano, calidad)) cerrar() }
    }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Crear PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre del archivo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Tamaño de hoja", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TamanoHoja.entries.take(2).forEach { t ->
                        FilterChip(selected = tamano == t, onClick = { tamano = t }, label = { Text(t.etiqueta) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TamanoHoja.entries.drop(2).forEach { t ->
                        FilterChip(selected = tamano == t, onClick = { tamano = t }, label = { Text(t.etiqueta) })
                    }
                }
                Text("Calidad", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(70 to "Liviano", 85 to "Normal", 95 to "Alta").forEach { (q, etiqueta) ->
                        FilterChip(selected = calidad == q, onClick = { calidad = q }, label = { Text(etiqueta) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { guardar.launch("$nombreLimpio.pdf") }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = {
                scope.launch {
                    val archivo = vm.pdfParaCompartir(nombreLimpio, tamano, calidad) ?: return@launch
                    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", archivo)
                    val envio = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(Intent.createChooser(envio, "Compartir PDF"))
                    cerrar()
                }
            }) { Text("Compartir") }
        },
    )
}

private fun nombrePorDefecto(): String =
    "Escaneo " + SimpleDateFormat("yyyy-MM-dd HH-mm", Locale.getDefault()).format(Date())
