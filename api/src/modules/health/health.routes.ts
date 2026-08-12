import { createRouter } from "sm-express-server";

import { asyncHandler } from "@/shared/middlewares/asyncHandler";

import { getHealth } from "./health.controller";

/**
 * Las rutas solo declaran y encadenan; ninguna lógica aquí.
 *
 * `asyncHandler` en todas: Express 4 no captura los rechazos de promesa de un handler async,
 * y sin él una petición que falle se queda colgada sin log y sin respuesta.
 */
export const healthRouter = createRouter("/health", (router) => {
  router.get("/", asyncHandler(getHealth));
});
