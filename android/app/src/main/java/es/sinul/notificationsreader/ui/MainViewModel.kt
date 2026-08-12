package es.sinul.notificationsreader.ui

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import es.sinul.notificationsreader.Locator
import es.sinul.notificationsreader.data.db.NotificationEntity
import es.sinul.notificationsreader.data.db.SyncStatus
import es.sinul.notificationsreader.work.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppInstalada(
    val packageName: String,
    val etiqueta: String,
    val seleccionada: Boolean,
)

data class Contadores(val pendientes: Int = 0, val enviadas: Int = 0, val fallidas: Int = 0)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = Locator.settings(app)
    private val dao = Locator.db(app).notificationDao()

    val ajustes = settings.ajustes.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        es.sinul.notificationsreader.data.prefs.Ajustes("", "", emptySet()),
    )

    val historial: StateFlow<List<NotificationEntity>> = dao.historial(200)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val contadores: StateFlow<Contadores> = dao.contadores()
        .map { filas ->
            Contadores(
                pendientes = filas.firstOrNull { it.status == SyncStatus.PENDING }?.total ?: 0,
                enviadas = filas.firstOrNull { it.status == SyncStatus.SENT }?.total ?: 0,
                fallidas = filas.firstOrNull { it.status == SyncStatus.FAILED }?.total ?: 0,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Contadores())

    private val _apps = MutableStateFlow<List<AppInstalada>>(emptyList())
    val apps: StateFlow<List<AppInstalada>> = _apps.asStateFlow()

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    init {
        // El deviceId se genera en el primer arranque; sin él, el envío iría con cadena vacía.
        viewModelScope.launch { settings.obtenerODeviceId() }
    }

    fun limpiarMensaje() {
        _mensaje.value = null
    }

    fun guardarEndpoint(url: String) = viewModelScope.launch {
        val limpia = url.trim()

        if (limpia.isNotEmpty() && !limpia.startsWith("https://")) {
            // http:// mandaría el contenido de las notificaciones y el token en claro por la
            // red. Se bloquea aquí en vez de dejarlo pasar con un aviso.
            _mensaje.value = "La URL debe empezar por https://"
            return@launch
        }

        settings.guardarEndpoint(limpia)
        _mensaje.value = "Endpoint guardado"
        // El trabajo que hubiera en cola podría estar esperando con la URL vieja.
        SyncScheduler.encolarReemplazando(getApplication())
    }

    fun probarConexion() = viewModelScope.launch {
        val endpoint = settings.leer().endpoint
        if (endpoint.isBlank()) {
            _mensaje.value = "Configura primero el endpoint"
            return@launch
        }

        val resultado = withContext(Dispatchers.IO) { Locator.api().probarConexion(endpoint) }
        _mensaje.value = resultado.fold(
            onSuccess = { "Conexión correcta: $it" },
            onFailure = { "No responde: ${it.message}" },
        )
    }

    fun cargarApps() = viewModelScope.launch {
        val seleccionadas = settings.leer().appsSeleccionadas
        val pm = getApplication<Application>().packageManager

        val lista = withContext(Dispatchers.IO) {
            pm.getInstalledApplications(0)
                // Las del sistema (más de 200 en un móvil normal) no publican notificaciones
                // que interese reenviar y harían la lista inmanejable. Las actualizadas por el
                // usuario sí se dejan: ahí caen Mensajes, Teléfono o Gmail en muchos móviles.
                .filter { info ->
                    info.flags and ApplicationInfo.FLAG_SYSTEM == 0 ||
                        info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0 ||
                        info.packageName in seleccionadas
                }
                .map { info ->
                    AppInstalada(
                        packageName = info.packageName,
                        etiqueta = pm.getApplicationLabel(info).toString(),
                        seleccionada = info.packageName in seleccionadas,
                    )
                }
                .sortedWith(compareByDescending<AppInstalada> { it.seleccionada }.thenBy { it.etiqueta.lowercase() })
        }

        _apps.value = lista
    }

    fun alternarApp(packageName: String) = viewModelScope.launch {
        val actuales = settings.leer().appsSeleccionadas
        val nuevas = if (packageName in actuales) actuales - packageName else actuales + packageName

        settings.guardarApps(nuevas)
        _apps.value = _apps.value.map {
            if (it.packageName == packageName) it.copy(seleccionada = packageName in nuevas) else it
        }
    }

    /** Devuelve las FAILED a la cola. Útil tras arreglar el endpoint o el servidor. */
    fun reintentarFallidas() = viewModelScope.launch {
        dao.cambiarEstadoGlobal(SyncStatus.FAILED, SyncStatus.PENDING)
        SyncScheduler.encolarReemplazando(getApplication())
        _mensaje.value = "Fallidas devueltas a la cola"
    }

    fun sincronizarAhora() = viewModelScope.launch {
        val pendientes = dao.cuantas(SyncStatus.PENDING)
        SyncScheduler.encolarReemplazando(getApplication())
        _mensaje.value = if (pendientes == 0) "No hay nada pendiente" else "Enviando $pendientes…"
    }
}
