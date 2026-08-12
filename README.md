# Notifications Reader

App Android que lee las notificaciones del móvil y las reenvía a un servidor propio, más el
backend que las recibe.

```
android/   app nativa (Kotlin, Compose, Room, WorkManager, AppAuth)
api/       backend receptor (Express + TypeScript + Prisma/MariaDB), puerto 4301
```

El login se hace contra el auth-server propio (`https://auth.sinul.es`, OAuth 2.1
Authorization Code + PKCE): la app abre la página de login en el navegador y vuelve con un
token que el backend verifica contra el JWKS del auth-server.

Cada subproyecto tiene su `CLAUDE.md` con los detalles.

## Cómo funciona

1. Un `NotificationListenerService` captura las notificaciones de las apps que hayas marcado.
2. Se guardan en una base de datos local **antes** de intentar enviarlas.
3. Un worker de WorkManager las manda por lotes de 50, esperando a que haya red y reintentando
   con backoff. Sin cobertura no se pierde ninguna.
4. El backend las guarda de forma idempotente: un reintento cuya respuesta se perdió no crea
   duplicados.

## Puesta en marcha

### Backend

```bash
cd api
cp .env.example .env     # ajusta DATABASE_URL
npm install              # el postinstall genera el cliente de Prisma
npm run db:migrate:deploy
npm run pm2:start
```

El `postinstall` (`prisma generate`) no es decorativo: el cliente se genera en `src/generated/`
y no se versiona, así que en un clone limpio `tsc` no compila sin él.

La base `notifications_reader` y su usuario ya están creados en el MariaDB de `sinul.es`.

Para exponerlo, `infra/nginx/notifications.sinul.es.conf` tiene el bloque de nginx de
referencia; el certificado se saca con `sudo certbot --nginx -d notifications.sinul.es`.

### App

```bash
cd android
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Luego, en la app:

1. **Inicio** → *Conceder* el acceso a notificaciones (se abre Ajustes del sistema).
2. **Inicio** → *Iniciar sesión* (se abre el navegador con la página del auth-server).
3. **Ajustes** → escribe la URL del backend (`https://…`, sin barra final) y *Probar conexión*.
4. **Apps** → marca las apps cuyas notificaciones quieres reenviar.

Mientras falte cualquiera de los cuatro pasos, la pantalla de inicio lo señala en rojo.

## Aviso

Esto captura el contenido íntegro de las notificaciones que marques: mensajes privados,
códigos de un solo uso, correos. Todo eso acaba en tu base de datos. El endpoint solo admite
HTTPS y siempre exige token, pero la decisión de qué apps vigilar es tuya y conviene pensarla.
