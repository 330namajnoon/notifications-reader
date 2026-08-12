import type { NextFunction, Request, Response } from "express";
import { ZodError } from "zod";

import { env } from "@/config/env";
import { AppError } from "@/shared/errors/AppError";
import { logger } from "@/shared/utils/logger";

/**
 * Último middleware de la cadena. Express reconoce que es un manejador de errores por tener
 * cuatro parámetros, así que `_next` debe seguir declarado aunque no se use.
 */
export function errorHandler(error: unknown, req: Request, res: Response, _next: NextFunction) {
  if (error instanceof ZodError) {
    res.status(400).json({
      error: "Datos inválidos",
      detalles: error.issues.map((i) => ({ campo: i.path.join("."), mensaje: i.message })),
    });
    return;
  }

  if (error instanceof AppError) {
    // El mensaje de un AppError está escrito para el cliente, así que se devuelve tal cual.
    res.status(error.statusCode).json({ error: error.message, detalles: error.detalles });
    return;
  }

  // Cualquier otra cosa es un fallo inesperado. El detalle va al log y nunca a la respuesta:
  // los mensajes internos filtran estructura de la base de datos, rutas del sistema y a veces
  // datos de otros usuarios.
  logger.error(`${req.method} ${req.originalUrl} →`, error);

  res.status(500).json({
    error: "Error interno del servidor",
    ...(env.isProduction ? {} : { detalles: error instanceof Error ? error.message : String(error) }),
  });
}
