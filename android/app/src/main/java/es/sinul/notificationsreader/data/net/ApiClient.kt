package es.sinul.notificationsreader.data.net

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class NotificacionDto(
    val deviceId: String,
    val packageName: String,
    val appLabel: String? = null,
    val notifKey: String,
    val title: String? = null,
    val text: String? = null,
    val subText: String? = null,
    val category: String? = null,
    val postedAt: Long,
)

@Serializable
private data class LoteDto(val notifications: List<NotificacionDto>)

@Serializable
data class RespuestaIngesta(val accepted: Int = 0, val duplicates: Int = 0)

/**
 * Resultado de un envío, separando los tres casos que la app trata de forma distinta:
 * reintentar más tarde, refrescar el token, o rendirse con estas notificaciones.
 */
sealed interface ResultadoEnvio {
    data class Ok(val respuesta: RespuestaIngesta) : ResultadoEnvio

    /** Fallo temporal: sin red, timeout, o el servidor devolvió 5xx. Se reintenta. */
    data class Reintentable(val motivo: String) : ResultadoEnvio

    /** El token no vale. Hay que refrescarlo o volver a loguear. */
    data object NoAutorizado : ResultadoEnvio

    /** 4xx que no es 401: el lote está mal y reintentarlo no lo va a arreglar. */
    data class Rechazado(val motivo: String) : ResultadoEnvio
}

class ApiClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        // El servidor puede añadir campos a la respuesta sin que la app deje de funcionar.
        ignoreUnknownKeys = true
        // Los null explícitos no aportan nada y engordan el cuerpo de lotes de 50.
        explicitNulls = false
    }

    fun enviar(endpoint: String, token: String, notificaciones: List<NotificacionDto>): ResultadoEnvio {
        val cuerpo = json.encodeToString(LoteDto(notificaciones))
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val peticion = Request.Builder()
            .url("$endpoint/notifications")
            .header("Authorization", "Bearer $token")
            .post(cuerpo)
            .build()

        return try {
            http.newCall(peticion).execute().use { respuesta ->
                when {
                    respuesta.isSuccessful -> {
                        val texto = respuesta.body.string()
                        ResultadoEnvio.Ok(
                            // Si el cuerpo no se puede leer pero el código fue 2xx, el servidor
                            // las guardó igual: perder el recuento no es motivo para reenviar.
                            runCatching { json.decodeFromString<RespuestaIngesta>(texto) }
                                .getOrElse { RespuestaIngesta(accepted = notificaciones.size) },
                        )
                    }

                    respuesta.code == 401 -> ResultadoEnvio.NoAutorizado

                    // 408 y 429 son 4xx pero sí tiene sentido reintentarlos: uno es un timeout
                    // del propio servidor y el otro es "vuelve más tarde".
                    respuesta.code in 400..499 && respuesta.code != 408 && respuesta.code != 429 ->
                        ResultadoEnvio.Rechazado("HTTP ${respuesta.code}")

                    else -> ResultadoEnvio.Reintentable("HTTP ${respuesta.code}")
                }
            }
        } catch (e: IOException) {
            ResultadoEnvio.Reintentable(e.message ?: "error de red")
        }
    }

    /** Comprobación manual desde la pantalla de ajustes. `/health` es público a propósito. */
    fun probarConexion(endpoint: String): Result<String> = try {
        val peticion = Request.Builder().url("$endpoint/health").get().build()
        http.newCall(peticion).execute().use { respuesta ->
            val texto = respuesta.body.string()
            if (respuesta.isSuccessful) Result.success(texto)
            else Result.failure(IOException("HTTP ${respuesta.code}"))
        }
    } catch (e: IOException) {
        Result.failure(e)
    }
}
