package io.github.jcarlosrt.librescan.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Acento = Color(0xFFFF4D2E)
val Escritorio = Color(0xFF1D2125)

private val Claro = lightColorScheme(
    primary = Acento,
    onPrimary = Color.White,
    secondaryContainer = Color(0xFF17191B),
    onSecondaryContainer = Color.White,
    background = Color(0xFFE9E8E5),
    surface = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
)

private val Oscuro = darkColorScheme(
    primary = Acento,
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFEEF0F1),
    onSecondaryContainer = Color(0xFF17191B),
    background = Color(0xFF121416),
    surface = Color(0xFF1B1E21),
    surfaceContainer = Color(0xFF22262A),
)

@Composable
fun LibreScanTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Oscuro else Claro, content = content)
}
