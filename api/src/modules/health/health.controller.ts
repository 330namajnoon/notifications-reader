import type { Request, Response } from "express";

import { obtenerEstado } from "./health.service";

/**
 * El controller solo traduce HTTP ↔ dominio: lee de `req`, llama al service y escribe en
 * `res`. Cualquier regla de negocio que aparezca aquí pertenece al service.
 */
export async function getHealth(_req: Request, res: Response) {
  const estado = await obtenerEstado();
  res.json(estado);
}
