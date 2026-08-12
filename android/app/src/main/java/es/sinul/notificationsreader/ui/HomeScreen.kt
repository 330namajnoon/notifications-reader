package es.sinul.notificationsreader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.sinul.notificationsreader.data.db.NotificationEntity
import es.sinul.notificationsreader.data.db.SyncStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    permisoConcedido: Boolean,
    sesionIniciada: Boolean,
    email: String?,
    endpoint: String,
    appsSeleccionadas: Int,
    contadores: Contadores,
    historial: List<NotificationEntity>,
    onAbrirAjustesNotificaciones: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onSincronizar: () -> Unit,
    onReintentarFallidas: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            // Los tres requisitos para que llegue algo al servidor, en el orden en que hay que
            // resolverlos. Sin esto, una app que "no envía nada" no dice por qué.
            TarjetaEstado(
                titulo = "Acceso a notificaciones",
                valor = if (permisoConcedido) "Concedido" else "Sin conceder",
                ok = permisoConcedido,
                accion = if (permisoConcedido) null else "Conceder" to onAbrirAjustesNotificaciones,
            )
        }

        item {
            TarjetaEstado(
                titulo = "Sesión",
                valor = if (sesionIniciada) email ?: "Sesión iniciada" else "Sin iniciar",
                ok = sesionIniciada,
                accion = if (sesionIniciada) "Cerrar sesión" to onLogout else "Iniciar sesión" to onLogin,
            )
        }

        item {
            TarjetaEstado(
                titulo = "Servidor",
                valor = endpoint.ifBlank { "Sin configurar" },
                ok = endpoint.isNotBlank(),
                accion = null,
            )
        }

        item {
            TarjetaEstado(
                titulo = "Apps vigiladas",
                valor = if (appsSeleccionadas == 0) "Ninguna seleccionada" else "$appsSeleccionadas apps",
                ok = appsSeleccionadas > 0,
                accion = null,
            )
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cola", style = MaterialTheme.typography.titleMedium)

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Contador("Pendientes", contadores.pendientes)
                        Contador("Enviadas", contadores.enviadas)
                        Contador("Fallidas", contadores.fallidas)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onSincronizar) { Text("Enviar ahora") }
                        if (contadores.fallidas > 0) {
                            OutlinedButton(onClick = onReintentarFallidas) { Text("Reintentar fallidas") }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Historial",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (historial.isEmpty()) {
            item {
                Text(
                    "Todavía no se ha capturado ninguna notificación.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        items(historial, key = { it.id }) { notificacion ->
            FilaNotificacion(notificacion)
            HorizontalDivider()
        }
    }
}

@Composable
private fun TarjetaEstado(
    titulo: String,
    valor: String,
    ok: Boolean,
    accion: Pair<String, () -> Unit>?,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ok) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.labelLarge)
                Text(valor, style = MaterialTheme.typography.bodyMedium)
            }

            accion?.let { (etiqueta, onClick) ->
                Button(onClick = onClick) { Text(etiqueta) }
            }
        }
    }
}

@Composable
private fun Contador(etiqueta: String, valor: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$valor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(etiqueta, style = MaterialTheme.typography.labelSmall)
    }
}

private val formatoHora = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

@Composable
private fun FilaNotificacion(notificacion: NotificationEntity) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                notificacion.appLabel ?: notificacion.packageName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                when (notificacion.status) {
                    SyncStatus.PENDING -> "pendiente"
                    SyncStatus.SENT -> "enviada"
                    SyncStatus.FAILED -> "fallida"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when (notificacion.status) {
                    SyncStatus.FAILED -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        notificacion.title?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        notificacion.text?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }

        Text(
            formatoHora.format(Date(notificacion.postedAt)) +
                (notificacion.lastError?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
