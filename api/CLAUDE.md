# CLAUDE.md

Guía para trabajar en `notifications-reader-api`.

# notifications-reader-api

Resource server que recibe las notificaciones capturadas por la app Android
(`../android`) y las guarda. No emite tokens: el login lo hace el `auth-server`
(`https://auth.sinul.es`) y aquí solo se **verifica** el JWT contra su JWKS.

Puerto **4301**. En el servidor estaban ocupados 4001, 4010, 4100 (auth-server), 4200 y 4243;
el 4300 se descartó porque en la máquina de desarrollo lo usa `cinemate/api`.

## Comandos

```bash
npm run dev              # tsx watch src/index.ts
npm run build            # tsc && tsc-alias -> dist/
npm run typecheck
npm test                 # vitest run
npm start                # node dist/index.js (requiere build previo)

npm run db:migrate       # prisma migrate dev
npm run db:migrate:deploy
npm run db:generate
npm run db:studio

npm run pm2:start        # build + pm2 start (app "notifications-reader-api")
npm run pm2:dev          # pm2 con recarga automática
npm run pm2:restart
npm run pm2:logs
```

## Endpoints

| Método | Ruta | Auth | Qué hace |
|---|---|---|---|
| `GET` | `/health` | pública | estado del proceso y de la base de datos |
| `POST` | `/notifications` | Bearer | ingesta de un lote (máx. 100), idempotente |
| `GET` | `/notifications` | Bearer | listado del usuario, paginado por cursor |

`POST /notifications` responde `{ accepted, duplicates }`. **Los duplicados no son un
error**: la app reintenta lotes cuya respuesta se perdió, y el `@@unique(userSub, notifKey,
postedAt)` del schema hace que ese reintento sea inofensivo. Si algún día se quita esa
restricción, cada timeout de red empezará a duplicar filas.

`userSub` sale siempre del claim `sub` del JWT, **nunca del body**. Si viniera del body,
cualquiera con un token válido podría escribir a nombre de otro usuario.

## Estructura

```
src/
├── index.ts        arranque y cierre elegante
├── app.ts          construye el Server sin escuchar → testeable
├── config/         env validado con zod, cliente único de Prisma
├── modules/        un dominio = una carpeta (health, notifications)
├── router/         registra los routers de los módulos
├── shared/         middlewares, errores, utils
└── types/          sm-express-server.d.ts y req.user
```

Dentro de un módulo la cadena es `routes → controller → service → repository`, y **el service
no importa express**: por eso se testea con una llamada a función y se puede reutilizar desde
un script o un cron. Un módulo no importa de otro; lo común sube a `shared/`.

Al añadir un módulo hay que registrarlo en `src/router/index.router.ts`. Si se olvida, sus
rutas simplemente no existen y la petición cae en el 404 genérico, sin ningún aviso.

## Trampas ya resueltas, no las deshagas

**Express 4 no captura errores de handlers async.** Todo handler va envuelto en
`asyncHandler`; sin él una promesa rechazada deja la petición colgada, sin log y sin respuesta.

**Los `paths` del tsconfig no existen en runtime.** El build es `tsc && tsc-alias` porque
`tsc` deja `@/config/env` tal cual en `dist/` y Node revienta con `MODULE_NOT_FOUND`. Si
`dev` funciona y `start` no, mira esto primero.

**`createController` de sm-express-server es la identidad** (`return action`). Es ayuda de
tipado, no captura nada.

**Un solo watch.** PM2 vigila (`watch: ["src"]` con `ignore_watch`) y `tsx` solo interpreta.
Los dos a la vez entran en bucle de reinicios.

**`STATIC_DIR=./public`.** El constructor de `Server` hace `express.static(direction)`: con
`"./"` se serviría el proyecto entero por HTTP, `.env` incluido.

## Auth

El `audience` a verificar es el **propio issuer** (`https://auth.sinul.es`), porque el
auth-server tiene `defaultResource: () => env.issuer`. Por eso `env.ts` tiene una sola
variable `AUTH_ISSUER` para las dos cosas. Algoritmos aceptados: `RS256`, `PS256`, `ES256` —
lista cerrada a propósito, `none` nunca.

Cuando un token válido da 401, por orden de probabilidad: `AUTH_ISSUER` no coincide con el
`iss` exacto (incluido el esquema); el token es opaco y no JWT (se ve a simple vista: un JWT
tiene tres partes separadas por puntos); o simplemente ha caducado.

El cliente OAuth de la app está registrado como `notifications-reader-android` en
`auth-server/packages/api/src/config/clients.ts` (`application_type: "native"`, redirect
`es.sinul.notificationsreader:/oauth2redirect`).

### Cliente de confianza (llamadas backend-a-backend)

`bellatools` (`../bellatools`) llama a `GET /notifications` desde su tool MCP
`get_notifications`, en nombre del único usuario de esta API, sin login interactivo: usa el
grant `client_credentials` del auth-server con el cliente `bellatools-service`
(`auth-server/CLAUDE.md`, sección "Client credentials"). Ese token no tiene cuenta real
detrás — `oidc-provider` pone `sub: sub || clientId`, así que su `sub` es el `client_id`.
`requireAuth.ts` reconoce `SERVICE_TRUSTED_CLIENT_ID` y remapea el `sub` efectivo a
`SERVICE_OWNER_SUB` (el `id` real en `users`), para que las notificaciones devueltas sean
las del dueño de la cuenta y no las de un usuario `bellatools-service` inexistente. Con
cualquiera de las dos variables vacía, esta vía queda desactivada y solo valen los tokens de
login normales (el caso de la app Android, sin cambios).

## Base de datos

MariaDB en el servidor (`ssh -p 5353 sinul.es`, misma instancia que kitchen y auth-server,
puerto 3306), con base y usuario propios. El cliente de Prisma se genera en
`src/generated/prisma` y está gitignorado.
