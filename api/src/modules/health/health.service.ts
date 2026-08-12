import { prisma } from "@/config/prisma";

export interface EstadoSalud {
  status: "ok";
  uptime: number;
  timestamp: string;
  db: "ok" | "ko";
}

/**
 * Aquí vive la lógica, y este fichero **no importa express** a propósito.
 *
 * Esa restricción es lo que da valor a la separación: un service que recibe datos y devuelve
 * datos se prueba con una llamada a función, sin levantar servidor ni fabricar objetos
 * req/res falsos, y se puede reutilizar tal cual desde un cron, un seed o un consumidor de
 * cola. En cuanto un service acepta un Request, pierde las tres cosas.
 */
/** Margen para la comprobación de base de datos, en milisegundos. */
const TIMEOUT_DB_MS = 2_000;

export async function obtenerEstado(): Promise<EstadoSalud> {
  let db: EstadoSalud["db"] = "ok";

  try {
    // Con la base de datos caída, `$queryRaw` no falla enseguida: espera al timeout del pool
    // de conexiones, que ronda los 10 segundos. Un healthcheck que tarda tanto es inútil,
    // porque el monitor que lo consulta habrá cortado mucho antes y verá el servicio como
    // caído del todo en vez de leer este "db: ko".
    await Promise.race([
      prisma.$queryRaw`SELECT 1`,
      new Promise((_, reject) =>
        setTimeout(() => reject(new Error("timeout comprobando la base de datos")), TIMEOUT_DB_MS),
      ),
    ]);
  } catch {
    // Un healthcheck informa, no explota: si la base de datos está caída queremos una
    // respuesta que lo diga, no un 500 que parezca que el servicio entero está muerto.
    db = "ko";
  }

  return {
    status: "ok",
    uptime: process.uptime(),
    timestamp: new Date().toISOString(),
    db,
  };
}
