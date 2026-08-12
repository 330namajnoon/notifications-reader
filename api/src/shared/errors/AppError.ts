/**
 * Error con significado HTTP. La diferencia con un Error normal es la intención: un AppError
 * lo lanza el código a propósito y su mensaje está pensado para llegar al cliente. Cualquier
 * otro error es un fallo inesperado y el manejador lo convierte en un 500 genérico, sin
 * filtrar detalles internos.
 */
export class AppError extends Error {
  constructor(
    readonly statusCode: number,
    message: string,
    readonly detalles?: unknown,
  ) {
    super(message);
    this.name = "AppError";
    Error.captureStackTrace?.(this, AppError);
  }
}

export const badRequest = (mensaje = "Petición inválida", detalles?: unknown) =>
  new AppError(400, mensaje, detalles);

export const unauthorized = (mensaje = "No autenticado") => new AppError(401, mensaje);

export const forbidden = (mensaje = "Sin permisos") => new AppError(403, mensaje);

export const notFound = (mensaje = "No encontrado") => new AppError(404, mensaje);

export const conflict = (mensaje = "Conflicto con el estado actual") => new AppError(409, mensaje);
