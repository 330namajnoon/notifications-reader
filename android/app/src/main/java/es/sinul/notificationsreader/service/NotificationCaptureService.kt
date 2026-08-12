package es.sinul.notificationsreader.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import es.sinul.notificationsreader.Locator
import es.sinul.notificationsreader.data.db.NotificationEntity
import es.sinul.notificationsreader.work.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Escucha las notificaciones del sistema y las mete en la cola local.
 *
 * Este servicio lo enlaza el sistema cuando el usuario concede el acceso en
 * Ajustes → Acceso a las notificaciones; no se arranca desde la app ni hace falta un
 * foreground service. `onNotificationPosted` corre en el hilo principal, así que todo lo que
 * toque la base de datos va a un scope propio con Dispatchers.IO.
 */
class NotificationCaptureService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notificacion = sbn.notification ?: return

        // Las de resumen de grupo ("3 mensajes nuevos") duplican el contenido de las
        // individuales, y las persistentes son el reproductor de música, la VPN o "cargando":
        // ruido constante que llenaría la cola sin aportar nada.
        if (notificacion.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (sbn.isOngoing) return
        // Las propias, o el envío de una notificación generaría otra en bucle.
        if (sbn.packageName == packageName) return

        val extras = notificacion.extras
        val titulo = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        // EXTRA_BIG_TEXT es el cuerpo completo cuando la notificación está expandida;
        // EXTRA_TEXT suele venir recortado con puntos suspensivos.
        val texto = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
        val subTexto = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

        // Una notificación sin título ni texto no tiene nada que mandar: son las de icono de
        // estado o placeholders que algunas apps publican mientras cargan.
        if (titulo.isNullOrBlank() && texto.isNullOrBlank()) return

        val entidad = NotificationEntity(
            packageName = sbn.packageName,
            appLabel = etiquetaDeApp(sbn.packageName),
            notifKey = sbn.key,
            title = titulo,
            text = texto,
            subText = subTexto,
            category = categoriaDe(notificacion),
            postedAt = sbn.postTime,
        )

        scope.launch {
            val ajustes = Locator.settings(applicationContext).leer()

            // El filtro se aplica aquí y no en el worker: lo que no está seleccionado no llega
            // ni a guardarse, así que la base local no acumula lo que nunca se va a enviar.
            if (sbn.packageName !in ajustes.appsSeleccionadas) return@launch

            val id = Locator.db(applicationContext).notificationDao().insertar(entidad)
            // -1 = la ignoró el índice único: ya estaba en la cola, no hay nada que encolar.
            if (id == -1L) return@launch

            Log.d(TAG, "encolada ${sbn.packageName} (${entidad.notifKey})")
            SyncScheduler.encolarAhora(applicationContext)
        }
    }

    /**
     * WhatsApp (y no es la única) deja `category` a null en la notificación principal y solo la
     * rellena en `publicVersion`, la copia reducida que se enseña en la pantalla de bloqueo.
     * Comprobado con `dumpsys notification`: las mismas notificaciones que llegan sin categoría
     * traen `category=msg` ahí dentro.
     */
    private fun categoriaDe(notificacion: Notification): String? =
        notificacion.category ?: notificacion.publicVersion?.category

    /**
     * El nombre visible de la app ("Telegram") solo lo sabe el móvil: el servidor únicamente
     * recibiría el packageName. Si la app se ha desinstalado entre medias, se queda a null.
     */
    private fun etiquetaDeApp(packageName: String): String? = runCatching {
        val pm = applicationContext.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrNull()

    companion object {
        private const val TAG = "CaptureService"
    }
}
