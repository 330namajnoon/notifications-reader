import { z } from "zod";

/** Tope de notificaciones por lote. Coincide con el tamaño de página del SyncWorker de la app. */
export const MAX_LOTE = 100;

/**
 * Una notificación tal y como la manda el móvil.
 *
 * `userSub` no está aquí a propósito: lo pone el backend desde el JWT. Si viniera en el body,
 * cualquiera con un token válido podría escribir notificaciones a nombre de otro usuario.
 */
const notificacionEntrante = z.object({
  deviceId: z.string().min(1).max(191),
  packageName: z.string().min(1).max(191),
  appLabel: z.string().max(191).nullish(),
  notifKey: z.string().min(1).max(191),
  title: z.string().max(10_000).nullish(),
  text: z.string().max(10_000).nullish(),
  subText: z.string().max(10_000).nullish(),
  category: z.string().max(64).nullish(),
  // Milisegundos desde epoch (sbn.postTime), que es lo que da Android sin ambigüedad de zona
  // horaria. Un ISO-8601 obligaría al móvil a formatear y a nosotros a confiar en su offset.
  postedAt: z.number().int().positive(),
});

export const crearNotificacionesBody = z.object({
  notifications: z.array(notificacionEntrante).min(1).max(MAX_LOTE),
});

export type NotificacionEntrante = z.infer<typeof notificacionEntrante>;
export type CrearNotificacionesBody = z.infer<typeof crearNotificacionesBody>;

/**
 * `query` llega siempre como texto: sin `z.coerce` un `?limit=50` sería la cadena "50" y las
 * comparaciones numéricas fallarían de formas que despistan, porque el valor "parece" número.
 */
export const listarNotificacionesQuery = z.object({
  limit: z.coerce.number().int().min(1).max(200).default(50),
  cursor: z.string().min(1).optional(),
  packageName: z.string().min(1).max(191).optional(),
});

export type ListarNotificacionesQuery = z.infer<typeof listarNotificacionesQuery>;
