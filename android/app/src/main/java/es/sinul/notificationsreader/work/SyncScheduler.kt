package es.sinul.notificationsreader.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object SyncScheduler {

    private const val TRABAJO_INMEDIATO = "sync-ahora"
    private const val TRABAJO_PERIODICO = "sync-periodico"

    private val conRed = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /**
     * Encola un envío. Es un trabajo **único** con política KEEP a propósito: una ráfaga de 40
     * notificaciones seguidas encolaría 40 workers, y el que ya está en marcha va a vaciar la
     * cola entera de todas formas.
     */
    fun encolarAhora(context: Context) {
        val peticion = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(conRed)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(TRABAJO_INMEDIATO, ExistingWorkPolicy.KEEP, peticion)
    }

    /**
     * Igual que el anterior pero pisando lo que hubiera. Para cuando el usuario acaba de
     * loguearse o de cambiar el endpoint: el trabajo en cola podría estar esperando con la
     * configuración vieja.
     */
    fun encolarReemplazando(context: Context) {
        val peticion = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(conRed)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(TRABAJO_INMEDIATO, ExistingWorkPolicy.REPLACE, peticion)
    }

    /**
     * Red de seguridad cada 15 minutos (el mínimo que permite WorkManager). Cubre el caso de
     * que el proceso muera con pendientes en cola y no llegue ninguna notificación nueva que
     * dispare el trabajo inmediato.
     */
    fun programarPeriodico(context: Context) {
        val peticion = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(conRed)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            TRABAJO_PERIODICO,
            // KEEP: con UPDATE o REPLACE, cada arranque de la app reiniciaría el intervalo y el
            // trabajo periódico no llegaría a ejecutarse nunca en un móvil que se abre a menudo.
            ExistingPeriodicWorkPolicy.KEEP,
            peticion,
        )
    }
}
