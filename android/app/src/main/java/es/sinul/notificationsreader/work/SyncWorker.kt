package es.sinul.notificationsreader.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import es.sinul.notificationsreader.Locator
import es.sinul.notificationsreader.data.db.NotificationEntity
import es.sinul.notificationsreader.data.db.SyncStatus
import es.sinul.notificationsreader.data.net.NotificacionDto
import es.sinul.notificationsreader.data.net.ResultadoEnvio
import net.openid.appauth.AuthorizationService

/**
 * Vacía la cola local contra el servidor.
 *
 * Va en un worker y no en el propio listener porque WorkManager sobrevive a que el proceso
 * muera, espera a que haya red y reintenta con backoff. El listener solo encola.
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ajustes = Locator.settings(applicationContext).leer()

        if (ajustes.endpoint.isBlank()) {
            Log.w(TAG, "sin endpoint configurado; la cola espera")
            // `success` y no `retry`: no hay nada que reintentar hasta que el usuario configure
            // la URL, y reintentar en bucle solo gastaría batería. Al guardar los ajustes se
            // vuelve a encolar el trabajo.
            return Result.success()
        }

        val dao = Locator.db(applicationContext).notificationDao()
        val servicioAuth = AuthorizationService(applicationContext)

        try {
            val token = Locator.auth(applicationContext).tokenValido(servicioAuth).getOrElse { error ->
                Log.w(TAG, "sin token válido: ${error.message}")
                // Sin sesión no se pierde nada: las notificaciones siguen en la cola hasta que
                // el usuario vuelva a loguear, y ahí se reencola el trabajo.
                return Result.success()
            }

            var enviadasEnEstaPasada = 0

            // Se vacía la cola por lotes en la misma ejecución mientras todo vaya bien: si hay
            // 500 pendientes tras un fin de semana sin cobertura, esperar a 500 despertares del
            // worker tardaría días.
            while (true) {
                val lote = dao.porEstado(SyncStatus.PENDING, TAMANO_LOTE)
                if (lote.isEmpty()) break

                val resultado = Locator.api().enviar(ajustes.endpoint, token, lote.map { it.aDto(ajustes.deviceId) })
                val ids = lote.map { it.id }

                when (resultado) {
                    is ResultadoEnvio.Ok -> {
                        dao.marcarEstado(ids, SyncStatus.SENT)
                        enviadasEnEstaPasada += lote.size
                        Log.d(TAG, "enviadas ${lote.size} (${resultado.respuesta.duplicates} ya estaban)")
                    }

                    is ResultadoEnvio.NoAutorizado -> {
                        // El token se ha invalidado a mitad de la tanda. Reintentar deja que
                        // performActionWithFreshTokens pida uno nuevo en la siguiente pasada.
                        dao.registrarIntentoFallido(ids, "401 no autorizado")
                        return Result.retry()
                    }

                    is ResultadoEnvio.Reintentable -> {
                        dao.registrarIntentoFallido(ids, resultado.motivo)
                        Log.w(TAG, "fallo temporal: ${resultado.motivo}")
                        return Result.retry()
                    }

                    is ResultadoEnvio.Rechazado -> {
                        // Un 400 no se arregla reintentando: el lote se marca como fallido para
                        // que no bloquee la cola, y queda visible en el historial de la app.
                        dao.marcarFallo(ids, SyncStatus.FAILED, resultado.motivo)
                        Log.e(TAG, "lote rechazado: ${resultado.motivo}")
                    }
                }
            }

            if (enviadasEnEstaPasada > 0) podarAntiguas(dao)

            return Result.success()
        } finally {
            // AuthorizationService mantiene una conexión con el Custom Tabs service; sin este
            // cierre el worker deja el binding abierto en cada ejecución.
            servicioAuth.dispose()
        }
    }

    /** El histórico completo vive en el servidor; en el móvil solo hace falta lo reciente. */
    private suspend fun podarAntiguas(dao: es.sinul.notificationsreader.data.db.NotificationDao) {
        val limite = System.currentTimeMillis() - RETENCION_MS
        val borradas = dao.podar(SyncStatus.SENT, limite)
        if (borradas > 0) Log.d(TAG, "podadas $borradas enviadas antiguas")
    }

    private fun NotificationEntity.aDto(deviceId: String) = NotificacionDto(
        deviceId = deviceId,
        packageName = packageName,
        appLabel = appLabel,
        notifKey = notifKey,
        title = title,
        text = text,
        subText = subText,
        category = category,
        postedAt = postedAt,
    )

    companion object {
        private const val TAG = "SyncWorker"

        /** Debe ser ≤ el MAX_LOTE del backend (100). */
        private const val TAMANO_LOTE = 50

        /** Siete días de historial local ya enviado. */
        private const val RETENCION_MS = 7L * 24 * 60 * 60 * 1000
    }
}
