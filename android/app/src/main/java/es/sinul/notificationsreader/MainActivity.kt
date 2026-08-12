package es.sinul.notificationsreader

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import es.sinul.notificationsreader.auth.AuthRepository
import es.sinul.notificationsreader.ui.AppFilterScreen
import es.sinul.notificationsreader.ui.HomeScreen
import es.sinul.notificationsreader.ui.MainViewModel
import es.sinul.notificationsreader.ui.SettingsScreen
import es.sinul.notificationsreader.ui.theme.NotificationsReaderTheme
import es.sinul.notificationsreader.work.SyncScheduler
import kotlinx.coroutines.launch
import net.openid.appauth.AuthorizationService

private enum class Destino(val ruta: String, val etiqueta: String, val icono: ImageVector) {
    INICIO("inicio", "Inicio", Icons.Filled.Home),
    APPS("apps", "Apps", Icons.Filled.Apps),
    AJUSTES("ajustes", "Ajustes", Icons.Filled.Settings),
}

class MainActivity : ComponentActivity() {

    /**
     * `AuthorizationService` abre un binding con el servicio de Custom Tabs, así que vive
     * ligado al ciclo de vida de la actividad y se cierra en onDestroy.
     */
    private lateinit var servicioAuth: AuthorizationService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        servicioAuth = AuthorizationService(this)

        setContent {
            NotificationsReaderTheme {
                Pantallas(auth = Locator.auth(this), servicioAuth = servicioAuth)
            }
        }
    }

    override fun onDestroy() {
        servicioAuth.dispose()
        super.onDestroy()
    }
}

@Composable
private fun Pantallas(auth: AuthRepository, servicioAuth: AuthorizationService) {
    val vm: MainViewModel = viewModel()
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val navController = rememberNavController()

    val sesionIniciada by auth.estaAutenticado.collectAsStateWithLifecycle()
    val ajustes by vm.ajustes.collectAsStateWithLifecycle()
    val contadores by vm.contadores.collectAsStateWithLifecycle()
    val historial by vm.historial.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsState()
    val mensaje by vm.mensaje.collectAsState()

    // El acceso a notificaciones no se concede con un diálogo de permiso: el usuario lo activa
    // en la pantalla de Ajustes del sistema, así que hay que releerlo al volver a la app.
    var permisoConcedido by remember { mutableStateOf(tienePermiso(contexto)) }

    val loginLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { resultado ->
        // También en los resultados cancelados: AppAuth mete ahí el motivo real del fallo.
        val datos = resultado.data ?: return@rememberLauncherForActivityResult

        scope.launch {
            val salida = auth.completarLogin(servicioAuth, datos)
            snackbar.showSnackbar(
                salida.fold(
                    onSuccess = { "Sesión iniciada" },
                    onFailure = { "No se pudo iniciar sesión: ${it.message}" },
                ),
            )
            // Puede haber notificaciones esperando en la cola desde antes del login.
            if (salida.isSuccess) SyncScheduler.encolarReemplazando(contexto)
        }
    }

    LaunchedEffect(mensaje) {
        mensaje?.let {
            snackbar.showSnackbar(it)
            vm.limpiarMensaje()
        }
    }

    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route ?: Destino.INICIO.ruta

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Destino.entries.forEach { destino ->
                    NavigationBarItem(
                        selected = rutaActual == destino.ruta,
                        onClick = {
                            navController.navigate(destino.ruta) {
                                popUpTo(Destino.INICIO.ruta) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(destino.icono, contentDescription = destino.etiqueta) },
                        label = { Text(destino.etiqueta) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destino.INICIO.ruta,
            modifier = Modifier.padding(padding),
        ) {
            composable(Destino.INICIO.ruta) {
                LaunchedEffect(Unit) { permisoConcedido = tienePermiso(contexto) }

                HomeScreen(
                    permisoConcedido = permisoConcedido,
                    sesionIniciada = sesionIniciada,
                    email = auth.emailUsuario(),
                    endpoint = ajustes.endpoint,
                    appsSeleccionadas = ajustes.appsSeleccionadas.size,
                    contadores = contadores,
                    historial = historial,
                    onAbrirAjustesNotificaciones = {
                        contexto.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                    onLogin = { loginLauncher.launch(auth.intentDeLogin(servicioAuth)) },
                    onLogout = { auth.cerrarSesion() },
                    onSincronizar = { vm.sincronizarAhora() },
                    onReintentarFallidas = { vm.reintentarFallidas() },
                )
            }

            composable(Destino.AJUSTES.ruta) {
                SettingsScreen(
                    endpointActual = ajustes.endpoint,
                    deviceId = ajustes.deviceId,
                    onGuardar = { vm.guardarEndpoint(it) },
                    onProbar = { vm.probarConexion() },
                )
            }

            composable(Destino.APPS.ruta) {
                AppFilterScreen(
                    apps = apps,
                    onCargar = { vm.cargarApps() },
                    onAlternar = { vm.alternarApp(it) },
                )
            }
        }
    }
}

private fun tienePermiso(contexto: android.content.Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(contexto).contains(contexto.packageName)
