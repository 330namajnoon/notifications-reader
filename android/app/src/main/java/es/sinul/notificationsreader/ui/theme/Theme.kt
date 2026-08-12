package es.sinul.notificationsreader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val VerdeOscuro = Color(0xFF1B5E3F)
private val VerdeClaro = Color(0xFF7FD1A8)

private val esquemaClaro = lightColorScheme(primary = VerdeOscuro, secondary = VerdeClaro)
private val esquemaOscuro = darkColorScheme(primary = VerdeClaro, secondary = VerdeOscuro)

@Composable
fun NotificationsReaderTheme(
    oscuro: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current

    // En Android 12+ el color dinámico toma la paleta del fondo de pantalla del usuario, que
    // es lo que espera ver en una app suya; el verde queda de reserva para versiones antiguas.
    val esquema = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (oscuro) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        oscuro -> esquemaOscuro
        else -> esquemaClaro
    }

    MaterialTheme(colorScheme = esquema, content = content)
}
