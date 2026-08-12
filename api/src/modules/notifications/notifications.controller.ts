import type { Request, Response } from "express";

import { unauthorized } from "@/shared/errors/AppError";

import { ingerirLote, listarNotificaciones } from "./notifications.service";
import type { CrearNotificacionesBody, ListarNotificacionesQuery } from "./notifications.schema";

/**
 * `req.user` está tipado como opcional porque la aumentación de Express vale para toda la
 * app, incluidas las rutas públicas. En estas rutas requireAuth ya ha pasado, pero se
 * comprueba igualmente: si algún día alguien añade la ruta a RUTAS_PUBLICAS por descuido,
 * esto falla con un 401 en vez de guardar notificaciones con `userSub` vacío.
 */
function sub(req: Request): string {
  if (!req.user?.sub) throw unauthorized();
  return req.user.sub;
}

export async function postNotifications(req: Request, res: Response) {
  const { notifications } = req.body as CrearNotificacionesBody;

  const resultado = await ingerirLote(sub(req), notifications);

  res.status(201).json(resultado);
}

export async function getNotifications(req: Request, res: Response) {
  const opciones = req.query as unknown as ListarNotificacionesQuery;

  const resultado = await listarNotificaciones(sub(req), opciones);

  res.json(resultado);
}
