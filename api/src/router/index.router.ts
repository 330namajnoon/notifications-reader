import type { RouterDefinition } from "sm-express-server";

import { healthRouter } from "@/modules/health";
import { notificationsRouter } from "@/modules/notifications";

/**
 * Único punto donde se registran los routers de los módulos.
 *
 * Al añadir un módulo, súmalo aquí. Si se olvida, sus rutas simplemente no existen y no hay
 * ningún aviso: la petición cae en el 404 genérico, que es un síntoma que no señala la causa.
 */
export function createRouters(): RouterDefinition[] {
  return [healthRouter, notificationsRouter];
}
