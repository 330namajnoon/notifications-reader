package es.sinul.notificationsreader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions

@Composable
fun SettingsScreen(
    endpointActual: String,
    deviceId: String,
    onGuardar: (String) -> Unit,
    onProbar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // `remember(endpointActual)` y no `remember {}`: el valor llega de un Flow y al principio
    // es cadena vacía; sin la clave, el campo se quedaría vacío para siempre.
    var texto by remember(endpointActual) { mutableStateOf(endpointActual) }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Servidor", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = texto,
            onValueChange = { texto = it },
            label = { Text("URL de la API") },
            placeholder = { Text("https://notifications.sinul.es") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            "Sin barra final. Las notificaciones se envían a esta URL + /notifications, con el " +
                "token del auth-server en la cabecera Authorization.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onGuardar(texto) }) { Text("Guardar") }
            OutlinedButton(onClick = onProbar) { Text("Probar conexión") }
        }

        Text("Dispositivo", style = MaterialTheme.typography.titleMedium)
        Text(
            deviceId.ifBlank { "generando…" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Identificador aleatorio generado por la app para distinguir este móvil de otros " +
                "de la misma cuenta. No identifica al dispositivo fuera de aquí.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
