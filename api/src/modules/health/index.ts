/**
 * API pública del módulo. Lo que no se exporte aquí es privado: se puede renombrar y mover
 * sin romper a nadie. Un módulo no importa de otro módulo — si dos necesitan lo mismo, o lo
 * compone quien los llama, o sube a `shared/`.
 */
export { healthRouter } from "./health.routes";
export { obtenerEstado } from "./health.service";
export type { EstadoSalud } from "./health.service";
