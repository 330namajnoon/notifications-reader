import cors from "cors";
import express from "express";
import helmet from "helmet";
import { Server } from "sm-express-server";

import { env } from "@/config/env";
import { createRouters } from "@/router/index.router";
import { errorHandler } from "@/shared/middlewares/errorHandler";
import { requireAuth } from "@/shared/middlewares/requireAuth";

/**
 * Construye la aplicación sin ponerla a escuchar, para que los tests de integración puedan
 * usar `createApp().app` con supertest sin ocupar un puerto.
 *
 * Sobre el orden de middlewares: el constructor de `Server` aplica en este orden fijo
 *   cors() → express.static(direction) → use[] (en orden) → routers[]
 * así que todo lo que deba ir *antes* de las rutas se pasa en el array `use`, y lo que deba
 * ir *después* (el manejador de errores) se añade a mano sobre `server.app`.
 */
export function createApp() {
  const server = new Server(
    env.port,
    // Fijado a ./public: la librería hace express.static(direction), y con "./" se serviría
    // el proyecto entero por HTTP, .env incluido.
    env.staticDir,
    [
      helmet(),
      // La librería ya aplica un cors() abierto a todo antes que esto. Este segundo cors,
      // con la lista blanca, es el que manda para las peticiones que traen Origin.
      cors({
        origin: env.corsOrigins.length > 0 ? env.corsOrigins : true,
        credentials: true,
      }),
      express.json({ limit: "1mb" }),
      express.urlencoded({ extended: true }),
      requireAuth,
    ],
    createRouters(),
    [],
  );

  // Detrás de nginx, Express necesita confiar en X-Forwarded-Proto/-For para que req.protocol
  // y req.ip reflejen la conexión real y no la del proxy.
  server.app.set("trust proxy", 1);

  // El manejador de errores va el último, después de los routers: Express solo le pasa el
  // control a un middleware de cuatro parámetros cuando alguien llama a next(error).
  server.app.use(errorHandler);

  return server;
}
