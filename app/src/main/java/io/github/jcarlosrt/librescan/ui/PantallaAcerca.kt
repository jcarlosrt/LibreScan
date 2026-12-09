package io.github.jcarlosrt.librescan.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.jcarlosrt.librescan.BuildConfig
import io.github.jcarlosrt.librescan.ScanViewModel

const val URL_GITHUB = "https://github.com/jcarlosrt/LibreScan"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaAcerca(vm: ScanViewModel) {
    val ctx = LocalContext.current

    fun abrir(url: String) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            // Sin navegador: la dirección queda visible en pantalla para copiarla
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Acerca de") },
                navigationIcon = { TextButton(onClick = { vm.atras() }) { Text("← Volver") } },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            HojaIlustracion(Modifier.width(84.dp).aspectRatio(3f / 4f))
            Spacer(Modifier.height(4.dp))
            Text("LibreScan", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "Versión ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Creado por JC Ruiz", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            Seccion(
                "De uso libre",
                "LibreScan es software libre y gratuito (licencia GPL-3.0). Puedes usarla, compartirla " +
                    "y modificarla sin pagar nada. Sin anuncios, sin suscripciones y sin rastreadores: " +
                    "tus documentos nunca salen del teléfono.",
            )
            Seccion(
                "Colabora",
                "El código fuente está abierto en GitHub. Puedes descargarlo, estudiarlo, reportar " +
                    "errores, proponer ideas o enviar tus mejoras. Toda ayuda es bienvenida.",
            )
            Button(onClick = { abrir(URL_GITHUB) }, modifier = Modifier.fillMaxWidth()) {
                Text("Ver el código en GitHub")
            }
            OutlinedButton(onClick = { abrir("$URL_GITHUB/issues") }, modifier = Modifier.fillMaxWidth()) {
                Text("Reportar un error o proponer una idea")
            }
            Text(
                URL_GITHUB,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Seccion(
                "Hecha con ayuda de IA",
                "LibreScan comenzó como una aplicación web y se pasó a Android nativo con la ayuda " +
                    "de Claude, el asistente de inteligencia artificial de Anthropic.",
            )
            Seccion(
                "Componentes de terceros",
                "Reconocimiento de texto con Tesseract y Tesseract4Android (licencia Apache 2.0).",
            )
            Text(
                "Hecho con ❤ para la comunidad",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Seccion(titulo: String, texto: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(texto, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
