package io.github.jcarlosrt.librescan.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.jcarlosrt.librescan.Aviso
import io.github.jcarlosrt.librescan.Formato
import io.github.jcarlosrt.librescan.ScanViewModel
import io.github.jcarlosrt.librescan.TamanoHoja
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PAQUETE_WHATSAPP = "com.whatsapp"
private const val PAQUETE_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
private const val PAQUETE_TELEGRAM = "org.telegram.messenger"
private const val PAQUETE_DRIVE = "com.google.android.apps.docs"

/**
 * Enviar o guardar el escaneo: compartir con cualquier app (WhatsApp, Telegram, correo,
 * Drive…), o guardarlo en el teléfono o en una nube con el selector de archivos de Android.
 */
@Composable
fun DialogoEnviar(vm: ScanViewModel, cerrar: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var nombre by rememberSaveable { mutableStateOf(nombrePorDefecto()) }
    var formato by rememberSaveable { mutableStateOf(Formato.PDF) }
    var tamano by rememberSaveable { mutableStateOf(TamanoHoja.AJUSTAR) }
    var calidad by rememberSaveable { mutableStateOf(85) }
    var pendientes by remember { mutableStateOf<List<File>>(emptyList()) }
    val nombreLimpio = nombre.trim().replace(Regex("[^\\p{L}\\p{N} ._-]"), "").ifBlank { nombrePorDefecto() }

    // Guardar un solo archivo: Android muestra su selector (Descargas, Drive, OneDrive, etc.)
    val guardarPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val archivo = pendientes.firstOrNull()
        if (uri != null && archivo != null) scope.launch { vm.guardarEn(uri, archivo) }
    }
    val guardarJpg = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        val archivo = pendientes.firstOrNull()
        if (uri != null && archivo != null) scope.launch { vm.guardarEn(uri, archivo) }
    }
    // Varias imágenes: se elige una carpeta
    val guardarCarpeta = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val lista = pendientes
        if (uri != null && lista.isNotEmpty()) scope.launch { vm.guardarEnCarpeta(uri, lista) }
    }

    fun conArchivos(accion: (List<File>) -> Unit) {
        if (vm.ocupado != null) return
        scope.launch {
            val archivos = vm.prepararArchivos(nombreLimpio, formato, tamano, calidad) ?: return@launch
            pendientes = archivos
            accion(archivos)
        }
    }

    fun enviarA(paquetes: List<String>, nombreApp: String) = conArchivos { archivos ->
        val base = intentoEnvio(ctx, archivos, nombreLimpio)
        val abierto = paquetes.any { paquete ->
            try {
                ctx.startActivity(Intent(base).setPackage(paquete))
                true
            } catch (e: ActivityNotFoundException) {
                false
            }
        }
        if (!abierto) vm.aviso = Aviso("$nombreApp no está instalado en este teléfono")
    }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Enviar o guardar") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre del archivo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Formato", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Formato.entries.forEach { f ->
                        FilterChip(selected = formato == f, onClick = { formato = f }, label = { Text(f.etiqueta) })
                    }
                }
                if (formato == Formato.PDF) {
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
                }
                Text("Calidad", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(70 to "Liviano", 85 to "Normal", 95 to "Alta").forEach { (q, etiqueta) ->
                        FilterChip(selected = calidad == q, onClick = { calidad = q }, label = { Text(etiqueta) })
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))

                val ocupado = vm.ocupado
                if (ocupado != null) {
                    Text(ocupado, style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                Text("Enviar por", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { enviarA(listOf(PAQUETE_WHATSAPP, PAQUETE_WHATSAPP_BUSINESS), "WhatsApp") },
                        modifier = Modifier.weight(1f),
                    ) { Text("WhatsApp") }
                    FilledTonalButton(
                        onClick = { enviarA(listOf(PAQUETE_TELEGRAM), "Telegram") },
                        modifier = Modifier.weight(1f),
                    ) { Text("Telegram") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { conArchivos { enviarPorCorreo(ctx, it, nombreLimpio) } },
                        modifier = Modifier.weight(1f),
                    ) { Text("Correo") }
                    FilledTonalButton(
                        onClick = { enviarA(listOf(PAQUETE_DRIVE), "Google Drive") },
                        modifier = Modifier.weight(1f),
                    ) { Text("Drive") }
                }
                Button(
                    onClick = {
                        conArchivos { archivos ->
                            val envio = intentoEnvio(ctx, archivos, nombreLimpio)
                            ctx.startActivity(Intent.createChooser(envio, "Compartir con…"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Otras apps…") }

                Text("Guardar", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(
                    onClick = {
                        conArchivos { archivos ->
                            when {
                                archivos.size > 1 -> guardarCarpeta.launch(null)
                                formato == Formato.PDF -> guardarPdf.launch(archivos[0].name)
                                else -> guardarJpg.launch(archivos[0].name)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("En el teléfono o en la nube…") }
                Text(
                    "Se abre el selector de Android: elige Descargas, Google Drive, OneDrive u otra nube que tengas instalada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = cerrar) { Text("Cerrar") } },
    )
}

/** Intent de envío con los archivos adjuntos y permiso de lectura para la app que los reciba. */
private fun intentoEnvio(ctx: Context, archivos: List<File>, asunto: String): Intent {
    val uris = archivos.map { FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", it) }
    val tipo = if (archivos.first().name.endsWith(".pdf")) "application/pdf" else "image/jpeg"
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(uris))
    }
    intent.type = tipo
    intent.putExtra(Intent.EXTRA_SUBJECT, asunto)
    val clip = ClipData.newRawUri(asunto, uris[0])
    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
    intent.clipData = clip
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return intent
}

/** Abre solo apps de correo (Gmail, Outlook…) con el escaneo adjunto. */
private fun enviarPorCorreo(ctx: Context, archivos: List<File>, asunto: String) {
    val envio = intentoEnvio(ctx, archivos, asunto)
        .putExtra(Intent.EXTRA_TEXT, "Te envío el documento escaneado con LibreScan.")
    val soloCorreo = Intent(envio).apply { selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")) }
    try {
        ctx.startActivity(soloCorreo)
    } catch (e: ActivityNotFoundException) {
        ctx.startActivity(Intent.createChooser(envio, "Enviar por correo"))
    }
}

fun nombrePorDefecto(): String =
    "Escaneo " + SimpleDateFormat("yyyy-MM-dd HH-mm", Locale.getDefault()).format(Date())
