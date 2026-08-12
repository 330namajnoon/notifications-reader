import { createRouter } from "sm-express-server";

import { asyncHandler } from "@/shared/middlewares/asyncHandler";
import { validate } from "@/shared/middlewares/validate";

import { getNotifications, postNotifications } from "./notifications.controller";
import { crearNotificacionesBody, listarNotificacionesQuery } from "./notifications.schema";

/**
 * `requireAuth` no se encadena aquí: se aplica globalmente en app.ts a todo lo que no esté en
 * su lista de rutas públicas, y /notifications no lo está.
 */
export const notificationsRouter = createRouter("/notifications", (router) => {
  router.post("/", validate({ body: crearNotificacionesBody }), asyncHandler(postNotifications));
  router.get("/", validate({ query: listarNotificacionesQuery }), asyncHandler(getNotifications));
});
