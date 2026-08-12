import { createApp } from "@/app";
import { env } from "@/config/env";
import { disconnectPrisma } from "@/config/prisma";
import { logger } from "@/shared/utils/logger";

const server = createApp();

server.start(() => {
  logger.info(`notifications-reader-api escuchando en el puerto ${env.port} (${env.nodeEnv})`);
});

/**
 * Cierre elegante: dejar de aceptar conexiones nuevas, esperar a las peticiones en curso y
 * cerrar Prisma. Sin esto, cada `pm2 reload` corta peticiones a medias — invisible en
 * desarrollo, molesto en producción y muy difícil de reproducir cuando alguien lo reporta.
 */
let cerrando = false;

async function cerrar(senal: string) {
  if (cerrando) return;
  cerrando = true;

  logger.info(`Recibida ${senal}, cerrando...`);

  // Red de seguridad: si algo se queda colgado, no dejamos el proceso zombi para siempre.
  const plazo = setTimeout(() => {
    logger.error("El cierre ha tardado demasiado, saliendo a la fuerza");
    process.exit(1);
  }, 10_000);
  plazo.unref();

  server.server.close(async () => {
    await disconnectPrisma();
    logger.info("Cerrado correctamente");
    process.exit(0);
  });
}

process.on("SIGINT", () => void cerrar("SIGINT"));
process.on("SIGTERM", () => void cerrar("SIGTERM"));

// Última red: un error que nadie ha capturado queda registrado antes de que PM2 reinicie.
process.on("unhandledRejection", (razon) => logger.error("Promesa rechazada sin gestionar:", razon));
process.on("uncaughtException", (error) => {
  logger.error("Excepción no capturada:", error);
  void cerrar("uncaughtException");
});
