import { z } from "zod";

/**
 * `health` no recibe entrada, así que este fichero está casi vacío a propósito: existe para
 * que el sitio donde van los esquemas de un módulo sea evidente al copiar esta carpeta.
 *
 * En un módulo real quedaría algo así, y se conecta en las rutas con el middleware
 * `validate({ body: crearAlgoBody, params: idParams })`:
 *
 *   export const idParams = z.object({ id: z.coerce.number().int().positive() })
 *   export const crearAlgoBody = z.object({
 *     nombre: z.string().min(1).max(120),
 *     activo: z.boolean().default(true),
 *   })
 *   export type CrearAlgoBody = z.infer<typeof crearAlgoBody>
 *
 * Nota sobre `params` y `query`: llegan siempre como texto, por eso `z.coerce`. Es el olvido
 * más habitual y da errores de tipo que despistan, porque el valor "parece" un número.
 */
export const healthResponse = z.object({
  status: z.literal("ok"),
  uptime: z.number(),
  timestamp: z.string(),
  db: z.enum(["ok", "ko"]),
});
