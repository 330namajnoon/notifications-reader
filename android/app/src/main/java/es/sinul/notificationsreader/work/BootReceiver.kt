package es.sinul.notificationsreader.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Tras reiniciar el móvil puede haber notificaciones sin enviar en la cola. El listener
 * arranca solo (lo enlaza el sistema), pero no encolará nada hasta que llegue una
 * notificación nueva, así que las pendientes se quedarían esperando.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        SyncScheduler.encolarAhora(context)
        SyncScheduler.programarPeriodico(context)
    }
}
