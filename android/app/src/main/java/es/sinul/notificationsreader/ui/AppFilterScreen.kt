package es.sinul.notificationsreader.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AppFilterScreen(
    apps: List<AppInstalada>,
    onCargar: () -> Unit,
    onAlternar: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // La lista se lee del PackageManager, que es caro: se carga al entrar en la pantalla y no
    // en cada recomposición.
    LaunchedEffect(Unit) { onCargar() }

    Column(modifier.fillMaxSize()) {
        Text(
            "Solo se capturan las notificaciones de las apps marcadas. Lo que no esté marcado " +
                "ni siquiera se guarda en el móvil.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )

        if (apps.isEmpty()) {
            Text("Cargando apps…", modifier = Modifier.padding(horizontal = 16.dp))
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize()) {
            items(apps, key = { it.packageName }) { app ->
                ListItem(
                    headlineContent = { Text(app.etiqueta) },
                    supportingContent = {
                        Text(app.packageName, style = MaterialTheme.typography.labelSmall)
                    },
                    trailingContent = {
                        Checkbox(checked = app.seleccionada, onCheckedChange = { onAlternar(app.packageName) })
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAlternar(app.packageName) },
                )
            }
        }
    }
}
