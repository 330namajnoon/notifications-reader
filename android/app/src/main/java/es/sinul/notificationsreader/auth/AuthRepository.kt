package es.sinul.notificationsreader.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import kotlin.coroutines.resume

/**
 * Login contra el auth-server propio (OAuth 2.1, Authorization Code + PKCE).
 *
 * AppAuth abre el navegador (Custom Tab) en vez de una WebView dentro de la app: es lo que
 * exige la RFC 8252 y lo que permite reutilizar la sesión del navegador. Una WebView, además,
 * dejaría a la app ver lo que el usuario teclea en la página de login.
 */
class AuthRepository(private val context: Context) {

    companion object {
        const val ISSUER = "https://auth.sinul.es"
        const val CLIENT_ID = "notifications-reader-android"
        const val REDIRECT_URI = "es.sinul.notificationsreader:/oauth2redirect"

        private const val PREFS = "auth"
        private const val CLAVE_ESTADO = "state"
    }

    private val configuracion = AuthorizationServiceConfiguration(
        Uri.parse("$ISSUER/auth"),
        Uri.parse("$ISSUER/token"),
        /* registrationEndpoint = */ null,
        Uri.parse("$ISSUER/session/end"),
    )

    /**
     * Los tokens van cifrados con una clave del keystore del dispositivo. Un
     * SharedPreferences normal es un XML en claro, legible con un backup o con root — y aquí
     * hay un refresh token que da acceso a la cuenta hasta que se revoque.
     *
     * `security-crypto` está marcada como deprecada por Jetpack sin que exista todavía un
     * sustituto directo: la alternativa sería cifrar a mano contra el Android Keystore, que es
     * exactamente lo que hace esta librería. Se mantiene hasta que haya recambio oficial; lo
     * que no vale es guardar el refresh token en claro por evitar un warning.
     */
    @Suppress("DEPRECATION")
    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            PREFS,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private val _estaAutenticado = MutableStateFlow(false)
    val estaAutenticado: StateFlow<Boolean> = _estaAutenticado.asStateFlow()

    private var estado: AuthState = leerEstado().also { _estaAutenticado.value = it.isAuthorized }

    private fun leerEstado(): AuthState {
        val serializado = prefs.getString(CLAVE_ESTADO, null) ?: return AuthState(configuracion)
        return runCatching { AuthState.jsonDeserialize(serializado) }.getOrElse { AuthState(configuracion) }
    }

    private fun guardarEstado() {
        prefs.edit().putString(CLAVE_ESTADO, estado.jsonSerializeString()).apply()
        _estaAutenticado.value = estado.isAuthorized
    }

    /** Intent que abre la página de login. Lo lanza MainActivity con un launcher de resultado. */
    fun intentDeLogin(servicio: AuthorizationService): Intent {
        val peticion = AuthorizationRequest.Builder(
            configuracion,
            CLIENT_ID,
            ResponseTypeValues.CODE,
            Uri.parse(REDIRECT_URI),
        )
            .setScopes("openid", "profile", "email", "offline_access")
            // Sin prompt=consent el auth-server ignora `offline_access` en silencio y no emite
            // refresh token: la sesión duraría lo que dure el access token y habría que volver
            // a loguear cada pocos minutos. Está documentado en el CLAUDE.md del auth-server.
            .setPrompt("consent")
            .build()

        return servicio.getAuthorizationRequestIntent(peticion)
    }

    /** Canjea el código por tokens. Devuelve el error legible si algo falla. */
    suspend fun completarLogin(servicio: AuthorizationService, datos: Intent): Result<Unit> {
        val respuesta = AuthorizationResponse.fromIntent(datos)
        val error = AuthorizationException.fromIntent(datos)

        estado.update(respuesta, error)
        guardarEstado()

        if (respuesta == null) {
            return Result.failure(Exception(error?.errorDescription ?: "login cancelado"))
        }

        return suspendCancellableCoroutine { cont ->
            servicio.performTokenRequest(respuesta.createTokenExchangeRequest()) { tokens, excepcion ->
                estado.update(tokens, excepcion)
                guardarEstado()

                if (tokens != null) cont.resume(Result.success(Unit))
                else cont.resume(Result.failure(Exception(excepcion?.errorDescription ?: "no se pudo obtener el token")))
            }
        }
    }

    /**
     * Devuelve un access token válido, refrescándolo si hace falta.
     *
     * `performActionWithFreshTokens` se encarga de decidir si toca refrescar; llamarlo siempre
     * evita la carrera de comprobar la caducidad por nuestra cuenta y que el token expire
     * entre la comprobación y el envío.
     */
    suspend fun tokenValido(servicio: AuthorizationService): Result<String> {
        if (!estado.isAuthorized) return Result.failure(IllegalStateException("sin sesión"))

        return suspendCancellableCoroutine { cont ->
            estado.performActionWithFreshTokens(servicio) { accessToken, _, excepcion ->
                guardarEstado()

                when {
                    accessToken != null -> cont.resume(Result.success(accessToken))
                    else -> cont.resume(
                        Result.failure(Exception(excepcion?.errorDescription ?: "no se pudo refrescar el token")),
                    )
                }
            }
        }
    }

    /**
     * Cierre de sesión local. No se revoca el refresh token en el servidor a propósito: si la
     * app se desinstala o el usuario cierra sesión, las notificaciones aún encoladas se
     * perderían igualmente, y revocar dejaría la cola local sin forma de vaciarse.
     */
    fun cerrarSesion() {
        estado = AuthState(configuracion)
        guardarEstado()
    }

    /** Email del usuario, del id_token. Solo para mostrarlo en la pantalla principal. */
    fun emailUsuario(): String? = estado.parsedIdToken?.additionalClaims?.get("email") as? String
}
