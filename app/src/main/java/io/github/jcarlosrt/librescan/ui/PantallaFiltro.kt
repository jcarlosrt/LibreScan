package io.github.jcarlosrt.librescan.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.jcarlosrt.librescan.Filtro
import io.github.jcarlosrt.librescan.ScanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaFiltro(vm: ScanViewModel) {
    val e = vm.edicion ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Filtro") },
                actions = { TextButton(onClick = { vm.volverAEsquinas() }) { Text("Esquinas") } },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Filtro.entries.forEach { f ->
                            FilterChip(
                                selected = e.filtro == f,
                                onClick = {
                                    e.filtro = f
                                    vm.actualizarVista()
                                },
                                label = { Text(f.etiqueta) },
                            )
                        }
                    }
                    if (e.filtro == Filtro.GRISES || e.filtro == Filtro.BN) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (e.filtro == Filtro.BN) "Más negro" else "Contraste",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                            Slider(
                                value = e.intensidad.toFloat(),
                                onValueChange = { e.intensidad = it.toInt() },
                                onValueChangeFinished = { vm.actualizarVista() },
                                valueRange = 0f..100f,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { vm.girar(-90) }) { Text("↺ Girar") }
                        OutlinedButton(onClick = { vm.girar(90) }) { Text("Girar ↻") }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { vm.guardarPagina() }, enabled = !e.procesando) { Text("Guardar página") }
                    }
                }
            }
        },
    ) { pad ->
        Box(
            Modifier.padding(pad).fillMaxSize().background(Escritorio).padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val vista = e.vista
            if (vista != null) {
                Image(
                    bitmap = vista,
                    contentDescription = "Vista previa",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().shadow(0.dp),
                )
            }
            if (e.procesando) CircularProgressIndicator(color = Acento)
        }
    }
}
