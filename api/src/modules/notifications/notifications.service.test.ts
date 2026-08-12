import { beforeEach, describe, expect, it, vi } from "vitest";

import { insertarLote, listarPorUsuario } from "./notifications.repository";
import { ingerirLote, listarNotificaciones } from "./notifications.service";
import type { NotificacionEntrante } from "./notifications.schema";

// El service no conoce Express, así que basta con doblar el repositorio y llamarlo.
vi.mock("./notifications.repository", () => ({
  insertarLote: vi.fn(),
  listarPorUsuario: vi.fn(),
}));

const notificacion = (extra: Partial<NotificacionEntrante> = {}): NotificacionEntrante => ({
  deviceId: "pixel-8",
  packageName: "org.telegram.messenger",
  appLabel: "Telegram",
  notifKey: "0|org.telegram.messenger|123|null|10123",
  title: "Ana",
  text: "¿Comemos?",
  subText: null,
  category: "msg",
  postedAt: 1_754_995_200_000,
  ...extra,
});

describe("ingerirLote", () => {
  beforeEach(() => {
    vi.mocked(insertarLote).mockReset();
  });

  it("guarda el lote con el userSub del token, no con nada del body", async () => {
    vi.mocked(insertarLote).mockResolvedValue(1);

    await ingerirLote("usuario-1", [notificacion()]);

    const filas = vi.mocked(insertarLote).mock.calls[0]![0];
    expect(filas).toHaveLength(1);
    expect(filas[0]!.userSub).toBe("usuario-1");
    expect(filas[0]!.postedAt).toEqual(new Date(1_754_995_200_000));
  });

  it("cuenta como duplicadas las que el móvil ya había mandado", async () => {
    // El repositorio inserta 1 de las 3: las otras dos ya estaban en la base de datos.
    vi.mocked(insertarLote).mockResolvedValue(1);

    const resultado = await ingerirLote("usuario-1", [
      notificacion({ notifKey: "a" }),
      notificacion({ notifKey: "b" }),
      notificacion({ notifKey: "c" }),
    ]);

    expect(resultado).toEqual({ accepted: 1, duplicates: 2 });
  });

  it("deduplica dentro del propio lote antes de tocar la base de datos", async () => {
    // Sin esto, MariaDB rechazaría el INSERT entero por la restricción única y la app se
    // quedaría reintentando el mismo lote para siempre.
    vi.mocked(insertarLote).mockResolvedValue(1);

    await ingerirLote("usuario-1", [notificacion(), notificacion()]);

    expect(vi.mocked(insertarLote).mock.calls[0]![0]).toHaveLength(1);
  });

  it("no confunde una actualización de la misma notificación con un duplicado", async () => {
    // Android reutiliza la `key` cuando una app actualiza su notificación; el postTime cambia
    // y esa versión nueva sí queremos guardarla.
    vi.mocked(insertarLote).mockResolvedValue(2);

    await ingerirLote("usuario-1", [
      notificacion({ postedAt: 1_754_995_200_000 }),
      notificacion({ postedAt: 1_754_995_260_000 }),
    ]);

    expect(vi.mocked(insertarLote).mock.calls[0]![0]).toHaveLength(2);
  });
});

describe("listarNotificaciones", () => {
  const fila = (id: string) => ({ id }) as Awaited<ReturnType<typeof listarPorUsuario>>[number];

  it("devuelve cursor cuando la página viene llena", async () => {
    vi.mocked(listarPorUsuario).mockResolvedValue([fila("a"), fila("b")]);

    const resultado = await listarNotificaciones("usuario-1", { limit: 2 });

    expect(resultado.nextCursor).toBe("b");
  });

  it("no devuelve cursor cuando ya no quedan más", async () => {
    vi.mocked(listarPorUsuario).mockResolvedValue([fila("a")]);

    const resultado = await listarNotificaciones("usuario-1", { limit: 2 });

    expect(resultado.nextCursor).toBeNull();
  });
});
