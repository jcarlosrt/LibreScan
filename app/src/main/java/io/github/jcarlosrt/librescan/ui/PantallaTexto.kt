package io.github.jcarlosrt.librescan.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.jcarlosrt.librescan.ScanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaTexto(vm: ScanViewModel) {
    val ctx = LocalContext.current
    val portapapeles = LocalClipboardManager.current
    val progreso = vm.progresoOcr

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Texto del documento") },
                navigationIcon = { TextButton(onClick = { vm.atras() }) { Text("← Volver") } },
            )
        },
        bottomBar = {
            BottomAppBar {
                OutlinedButton(
                    onClick = {
                        portapapeles.setText(AnnotatedString(vm.textoOcr))
                        vm.aviso = io.github.jcarlosrt.librescan.Aviso("Texto copiado")
                    },
                    enabled = vm.textoOcr.isNotBlank(),
                    modifier = Modifier.weight(1f).padding(start = 8.dp, end = 6.dp),
                ) { Text("Copiar") }
                Button(
                    onClick = {
                        val envio = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, vm.textoOcr)
                        }
                        ctx.startActivity(Intent.createChooser(envio, "Compartir texto"))
                    },
                    enabled = vm.textoOcr.isNotBlank(),
                    modifier = Modifier.weight(1f).padding(start = 6.dp, end = 8.dp),
                ) { Text("Compartir") }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (progreso != null) {
                Text(progreso, style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Text(
                    "Puedes corregir el texto antes de copiarlo. Todo se lee en el teléfono, sin Internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedTextField(
                value = vm.textoOcr,
                onValueChange = { vm.textoOcr = it },
                modifier = Modifier.fillMaxWidth().weight(1f),
                placeholder = { Text("El texto aparecerá aquí…") },
            )
        }
    }
}
