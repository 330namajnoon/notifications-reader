package es.sinul.notificationsreader.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ajustes")

data class Ajustes(
    /** URL base de la API, sin barra final. Vacía mientras el usuario no la configure. */
    val endpoint: String,
    val deviceId: String,
    /** packageNames cuyas notificaciones se envían. Vacío = no se envía nada. */
    val appsSeleccionadas: Set<String>,
)

/**
 * Ajustes en DataStore. No guarda tokens: esos van cifrados en [es.sinul.notificationsreader.auth.AuthRepository],
 * porque un fichero de preferencias en claro es legible por cualquiera con acceso root o un
 * backup del dispositivo.
 */
class SettingsRepository(private val context: Context) {

    private object Claves {
        val ENDPOINT = stringPreferencesKey("endpoint")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val APPS = stringSetPreferencesKey("apps_seleccionadas")
    }

    val ajustes: Flow<Ajustes> = context.dataStore.data.map { prefs ->
        Ajustes(
            endpoint = prefs[Claves.ENDPOINT].orEmpty(),
            deviceId = prefs[Claves.DEVICE_ID].orEmpty(),
            appsSeleccionadas = prefs[Claves.APPS].orEmpty(),
        )
    }

    suspend fun leer(): Ajustes = ajustes.first()

    /**
     * Normaliza la URL al guardarla: sin espacios y sin barra final. Así el resto del código
     * puede concatenar "/notifications" sin comprobar nada, y no aparecen rutas con doble
     * barra que algunos proxies tratan como recurso distinto.
     */
    suspend fun guardarEndpoint(url: String) {
        context.dataStore.edit { it[Claves.ENDPOINT] = url.trim().trimEnd('/') }
    }

    suspend fun guardarApps(packages: Set<String>) {
        context.dataStore.edit { it[Claves.APPS] = packages }
    }

    /**
     * Identificador propio del dispositivo, generado la primera vez y estable a partir de
     * ahí. No se usa `ANDROID_ID` ni nada parecido: son identificadores del móvil que sirven
     * para rastrear al usuario entre apps, y aquí solo hace falta distinguir "este móvil" de
     * "el otro móvil" dentro de la misma cuenta.
     */
    suspend fun obtenerODeviceId(): String {
        val actual = context.dataStore.data.first()[Claves.DEVICE_ID]
        if (!actual.isNullOrBlank()) return actual

        val nuevo = UUID.randomUUID().toString()
        context.dataStore.edit { it[Claves.DEVICE_ID] = nuevo }
        return nuevo
    }
}
