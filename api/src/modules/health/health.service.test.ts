import { beforeEach, describe, expect, it, vi } from "vitest";

import { prisma } from "@/config/prisma";

import { obtenerEstado } from "./health.service";

// El service no conoce Express, así que se prueba llamándolo y ya. Solo hay que doblar
// Prisma; no hace falta servidor, ni supertest, ni objetos req/res falsos. Ese es
// justamente el motivo de que la lógica viva en el service y no en el controller.
//
// vitest eleva las llamadas a vi.mock por encima de los imports, así que el doble ya está
// puesto cuando health.service importa el cliente.
vi.mock("@/config/prisma", () => ({
  prisma: { $queryRaw: vi.fn() },
}));

describe("obtenerEstado", () => {
  beforeEach(() => {
    vi.mocked(prisma.$queryRaw).mockResolvedValue([{ 1: 1 }]);
  });

  it("informa de que el servicio y la base de datos están sanos", async () => {
    const estado = await obtenerEstado();

    expect(estado.status).toBe("ok");
    expect(estado.db).toBe("ok");
    expect(estado.uptime).toBeGreaterThan(0);
  });

  it("no lanza si la base de datos falla, lo refleja en la respuesta", async () => {
    vi.mocked(prisma.$queryRaw).mockRejectedValueOnce(new Error("sin conexión"));

    const estado = await obtenerEstado();

    // Un healthcheck informa, no explota: si devolviera 500 no se distinguiría "la base de
    // datos está caída" de "el servicio entero está muerto".
    expect(estado.status).toBe("ok");
    expect(estado.db).toBe("ko");
  });
});
