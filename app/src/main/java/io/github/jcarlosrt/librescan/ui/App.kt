package io.github.jcarlosrt.librescan.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.jcarlosrt.librescan.Pantalla
import io.github.jcarlosrt.librescan.ScanViewModel

@Composable
fun App(vm: ScanViewModel) {
    BackHandler(enabled = vm.pantalla != Pantalla.INICIO) { vm.atras() }

    when (vm.pantalla) {
        Pantalla.INICIO -> PantallaInicio(vm)
        Pantalla.ESQUINAS -> PantallaEsquinas(vm)
        Pantalla.FILTRO -> PantallaFiltro(vm)
        Pantalla.TEXTO -> PantallaTexto(vm)
        Pantalla.ACERCA -> PantallaAcerca(vm)
    }

    val ocupado = vm.ocupado
    if (ocupado != null) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x66000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            Card {
                Row(
                    Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text(ocupado)
                }
            }
        }
    }
}
