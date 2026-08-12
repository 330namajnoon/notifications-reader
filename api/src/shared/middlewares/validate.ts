import type { NextFunction, Request, RequestHandler, Response } from "express";
import type { ZodTypeAny } from "zod";

interface EsquemasRuta {
  body?: ZodTypeAny;
  params?: ZodTypeAny;
  query?: ZodTypeAny;
}

/**
 * Valida la petición antes de que llegue al controller, y sustituye los valores originales
 * por los ya parseados (con sus coerciones aplicadas: números que venían como texto en la
 * query, fechas, valores por defecto...).
 *
 * Dos ventajas sobre validar dentro del controller: este recibe datos con el tipo correcto y
 * sin comprobaciones defensivas repartidas, y el esquema pasa a ser la documentación del
 * endpoint —una que no se queda desactualizada, porque es la que se ejecuta.
 *
 * Los ZodError los recoge errorHandler y los convierte en un 400 con la lista de campos.
 */
export function validate(esquemas: EsquemasRuta): RequestHandler {
  return (req: Request, _res: Response, next: NextFunction) => {
    try {
      // Los casts son inevitables: zod devuelve `unknown` y los tipos de Express para
      // `params` y `query` son diccionarios de strings, más estrechos que el resultado ya
      // parseado (donde un id puede ser number gracias a z.coerce).
      if (esquemas.params) {
        req.params = esquemas.params.parse(req.params) as typeof req.params;
      }
      if (esquemas.query) {
        Object.assign(req.query, esquemas.query.parse(req.query));
      }
      if (esquemas.body) {
        req.body = esquemas.body.parse(req.body);
      }
      next();
    } catch (error) {
      next(error);
    }
  };
}
