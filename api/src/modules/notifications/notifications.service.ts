import { insertarLote, listarPorUsuario } from "./notifications.repository";
import type { ListarNotificacionesQuery, NotificacionEntrante } from "./notifications.schema";

export interface ResultadoIngesta {
  /** Cuántas se guardaron por primera vez. */
  accepted: number;
  /** Cuántas venían repetidas — reintentos del móvil, no un error. */
  duplicates: number;
}

/**
 * La lógica vive aquí y este fichero no importa express: así se prueba con una llamada a
 * función y se puede reutilizar desde un script o un consumidor de cola.
 */
export async function ingerirLote(
  userSub: string,
  entrantes: NotificacionEntrante[],
): Promise<ResultadoIngesta> {
  // El móvil puede mandar la misma notificación dos veces dentro del mismo lote (una captura
  // repetida antes de que la cola se vaciara). MariaDB rechazaría el INSERT entero por la
  // restricción única, así que se deduplica antes de llegar a la base de datos.
  const vistas = new Set<string>();
  const filas = [];

  for (const n of entrantes) {
    const postedAt = new Date(n.postedAt);
    const clave = `${n.notifKey}|${postedAt.getTime()}`;
    if (vistas.has(clave)) continue;
    vistas.add(clave);

    filas.push({
      userSub,
      deviceId: n.deviceId,
      packageName: n.packageName,
      appLabel: n.appLabel ?? null,
      notifKey: n.notifKey,
      title: n.title ?? null,
      text: n.text ?? null,
      subText: n.subText ?? null,
      category: n.category ?? null,
      postedAt,
    });
  }

  const accepted = await insertarLote(filas);

  // Los duplicados se cuentan sobre el lote original: para la app, "he mandado 20 y las 20
  // están guardadas" es lo que necesita saber para borrarlas de su cola local.
  return { accepted, duplicates: entrantes.length - accepted };
}

export async function listarNotificaciones(userSub: string, opciones: ListarNotificacionesQuery) {
  const notificaciones = await listarPorUsuario(userSub, opciones);

  return {
    notifications: notificaciones,
    // El cursor apunta al último elemento devuelto; si la página no viene llena, no hay más.
    nextCursor:
      notificaciones.length === opciones.limit
        ? (notificaciones[notificaciones.length - 1]?.id ?? null)
        : null,
  };
}
