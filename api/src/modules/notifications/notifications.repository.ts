import { prisma } from "@/config/prisma";

import type { ListarNotificacionesQuery } from "./notifications.schema";

/** Fila lista para insertar: ya con el `userSub` del token y las fechas como Date. */
export interface FilaNotificacion {
  userSub: string;
  deviceId: string;
  packageName: string;
  appLabel: string | null;
  notifKey: string;
  title: string | null;
  text: string | null;
  subText: string | null;
  category: string | null;
  postedAt: Date;
}

/**
 * Inserta el lote ignorando las que ya existían y devuelve cuántas se crearon de verdad.
 *
 * `skipDuplicates` se apoya en el `@@unique(userSub, notifKey, postedAt)` del schema: es lo
 * que convierte un reintento del móvil en una operación inofensiva en vez de en duplicados.
 * Sin él, un `createMany` con una sola fila repetida abortaría el lote entero con P2002 y la
 * app reintentaría en bucle sin poder avanzar nunca.
 */
export async function insertarLote(filas: FilaNotificacion[]): Promise<number> {
  const { count } = await prisma.notification.createMany({
    data: filas,
    skipDuplicates: true,
  });

  return count;
}

/**
 * Paginación por cursor y no por `skip`: con un `offset` grande MariaDB recorre y descarta
 * todas las filas anteriores, y además una notificación nueva insertada entre dos páginas
 * desplaza el resto y hace que se repita o se salte un elemento.
 */
export async function listarPorUsuario(userSub: string, opciones: ListarNotificacionesQuery) {
  return prisma.notification.findMany({
    where: {
      userSub,
      ...(opciones.packageName ? { packageName: opciones.packageName } : {}),
    },
    orderBy: [{ postedAt: "desc" }, { id: "desc" }],
    take: opciones.limit,
    ...(opciones.cursor ? { cursor: { id: opciones.cursor }, skip: 1 } : {}),
  });
}
