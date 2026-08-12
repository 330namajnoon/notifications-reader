import { env } from "@/config/env";

/**
 * Logger mínimo, en la línea del que ya usa auth-server. En producción emite JSON en una
 * línea, que es lo que PM2 guarda en sus ficheros de log y lo que un agregador sabe leer;
 * en desarrollo, texto legible.
 *
 * Si algún proyecto necesita más (correlación de peticiones, niveles configurables,
 * redacción de campos sensibles), el sitio para cambiarlo es este fichero: nadie llama a
 * console.* directamente, así que sustituirlo por pino es un cambio local.
 */
type Nivel = "info" | "warn" | "error" | "debug";

function emitir(nivel: Nivel, args: unknown[]) {
  if (env.isProduction) {
    const mensaje = args
      .map((a) => (a instanceof Error ? (a.stack ?? a.message) : typeof a === "string" ? a : JSON.stringify(a)))
      .join(" ");
    console[nivel === "debug" ? "log" : nivel](
      JSON.stringify({ nivel, hora: new Date().toISOString(), mensaje }),
    );
    return;
  }

  const etiqueta = { info: "[INFO]", warn: "[WARN]", error: "[ERROR]", debug: "[DEBUG]" }[nivel];
  console[nivel === "debug" ? "log" : nivel](etiqueta, ...args);
}

export const logger = {
  info: (...args: unknown[]) => emitir("info", args),
  warn: (...args: unknown[]) => emitir("warn", args),
  error: (...args: unknown[]) => emitir("error", args),
  debug: (...args: unknown[]) => {
    if (!env.isProduction) emitir("debug", args);
  },
};
