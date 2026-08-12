import type { NextFunction, Request, RequestHandler, Response } from "express";

/**
 * Envuelve un handler async para que un rechazo de promesa acabe en `next(error)`.
 *
 * Express 4 no captura errores de funciones async: si un `await` falla dentro de un handler,
 * el error se pierde, el manejador de errores no se entera y la petición se queda colgada
 * hasta que el cliente expira, sin log y sin respuesta. Es de los fallos más desconcertantes
 * de depurar porque no deja rastro en ningún sitio.
 *
 * `createController` de sm-express-server no hace esto: es la identidad, un ayudante de
 * tipado. Así que toda ruta debería pasar por aquí.
 */
export function asyncHandler(
  handler: (req: Request, res: Response, next: NextFunction) => Promise<unknown> | unknown,
): RequestHandler {
  return (req, res, next) => {
    Promise.resolve(handler(req, res, next)).catch(next);
  };
}
