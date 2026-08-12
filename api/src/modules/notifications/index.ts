/**
 * API pública del módulo. Lo demás es privado y se puede mover sin romper a nadie.
 */
export { notificationsRouter } from "./notifications.routes";
export { ingerirLote, listarNotificaciones } from "./notifications.service";
export type { ResultadoIngesta } from "./notifications.service";
