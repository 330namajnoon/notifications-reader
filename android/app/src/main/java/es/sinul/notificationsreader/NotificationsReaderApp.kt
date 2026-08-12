package es.sinul.notificationsreader

import android.app.Application
import android.content.Context
import es.sinul.notificationsreader.auth.AuthRepository
import es.sinul.notificationsreader.data.db.AppDatabase
import es.sinul.notificationsreader.data.net.ApiClient
import es.sinul.notificationsreader.data.prefs.SettingsRepository
import es.sinul.notificationsreader.work.SyncScheduler

/**
 * Localizador de dependencias a mano. Para una app de cinco pantallas, Hilt añadiría un
 * plugin, generación de código y anotaciones por todas partes sin resolver ningún problema
 * que esto no resuelva.
 *
 * Todo son singletons porque el listener, los workers y la UI viven en el mismo proceso y
 * comparten la misma base de datos y el mismo estado de sesión.
 */
object Locator {
    @Volatile private var settings: SettingsRepository? = null

    @Volatile private var auth: AuthRepository? = null

    @Volatile private var api: ApiClient? = null

    fun db(context: Context): AppDatabase = AppDatabase.obtener(context)

    fun settings(context: Context): SettingsRepository =
        settings ?: synchronized(this) {
            settings ?: SettingsRepository(context.applicationContext).also { settings = it }
        }

    fun auth(context: Context): AuthRepository =
        auth ?: synchronized(this) {
            auth ?: AuthRepository(context.applicationContext).also { auth = it }
        }

    fun api(): ApiClient =
        api ?: synchronized(this) {
            api ?: ApiClient().also { api = it }
        }
}

class NotificationsReaderApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SyncScheduler.programarPeriodico(this)
    }
}
