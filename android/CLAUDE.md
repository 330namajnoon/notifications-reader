# CLAUDE.md

Guía para trabajar en la app Android de Notifications Reader.

# App

Captura las notificaciones del móvil y las reenvía a `notifications-reader-api` (`../api`),
autenticando contra el auth-server propio (`https://auth.sinul.es`) con OAuth 2.1
Authorization Code + PKCE.

`applicationId` / `namespace`: `es.sinul.notificationsreader`.

## Comandos

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew assembleDebug
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew installDebug   # con el móvil conectado
```

El APK sale en `app/build/outputs/apk/debug/app-debug.apk`.

`JAVA_HOME` hace falta porque en esta máquina no hay Android Studio: el JDK viene de Homebrew
(`openjdk@17`) y el SDK de `android-commandlinetools`, apuntado desde `local.properties`
(fichero local, no versionado).

## Versiones: por qué estas y no otras

**AGP 9.3.1 con Gradle 9.5.0.** AGP 9.x exige Gradle 9.5 como mínimo y lo dice con un error
explícito si no coincide.

**Sin el plugin `org.jetbrains.kotlin.android`.** Desde AGP 9 el soporte de Kotlin va
incorporado en el plugin de Android, y aplicar los dos falla al configurar el proyecto. Los
plugins de Compose, serialization y KSP sí siguen haciendo falta.

**`compileSdk = 37` con `targetSdk = 36`.** Las versiones actuales de androidx (core-ktx 1.19,
lifecycle 2.11) exigen compilar contra 37. Compilar contra una API no cambia el comportamiento
en tiempo de ejecución; eso lo decide `targetSdk`.

**`minSdk = 26.`** Por debajo hacen falta ramas por versión para el listener y los canales de
notificación, y no compensa en una app de uso propio.

## Cómo encaja

```
NotificationCaptureService  captura y filtra → guarda en Room (PENDING)
        ↓ encola trabajo único
SyncWorker (WorkManager)    coge lotes de 50 → POST /notifications → marca SENT
        ↑ token
AuthRepository (AppAuth)    login en el navegador, tokens en EncryptedSharedPreferences
```

`Locator` (en `NotificationsReaderApp.kt`) es el localizador de dependencias a mano. Todo son
singletons porque el listener, los workers y la UI viven en el mismo proceso y comparten la
misma base de datos y el mismo estado de sesión.

## Detalles que cuestan una tarde

**El acceso a notificaciones no se pide con un diálogo de permiso.** Se concede en
Ajustes → Acceso a las notificaciones. La app solo puede abrir esa pantalla
(`Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`) y comprobar el estado con
`NotificationManagerCompat.getEnabledListenerPackages()`.

**Se guarda en local antes de enviar.** Esa es la razón de que exista la tabla de Room: si se
enviara directo desde el listener, un móvil sin cobertura perdería la notificación sin rastro.

**El trabajo de envío es único (`ExistingWorkPolicy.KEEP`).** Una ráfaga de 40 notificaciones
encolaría 40 workers, y el que ya está en marcha vacía la cola entera igualmente.

**`prompt=consent` en la petición de autorización.** Sin él, el auth-server ignora
`offline_access` en silencio y no emite refresh token; la sesión duraría lo que dure el access
token. Está documentado también en el `CLAUDE.md` del auth-server.

**Nada de valores por defecto en los parámetros del DAO de Room.** Room genera la
implementación de la interfaz y los argumentos por defecto de Kotlin se compilan a un método
sintético que no sabe implementar.

**El esquema del redirect está en tres sitios y deben coincidir**: `manifestPlaceholders`
(`app/build.gradle.kts`), `AuthRepository.REDIRECT_URI`, y `redirect_uris` del cliente
`notifications-reader-android` en `config/clients.ts` del auth-server. Si no coinciden, el
navegador vuelve con un intent que no recoge nadie y el login se queda a medias sin error.

**`AuthorizationService` hay que cerrarlo** (`dispose()`): mantiene un binding con el servicio
de Custom Tabs. Se hace en `onDestroy` de la actividad y en el `finally` del worker.

## Privacidad

Esta app ve el contenido íntegro de las notificaciones que el usuario marque: mensajes
privados, códigos de un solo uso, correos. Por eso el filtro por app es una lista blanca (lo
no marcado ni siquiera se guarda), el endpoint solo admite `https://`, y el envío siempre lleva
token. No añadas un modo "enviar todo" ni un endpoint sin autenticación "para probar".
