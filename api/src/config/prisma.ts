import { PrismaMariaDb } from "@prisma/adapter-mariadb";

import { PrismaClient } from "@/generated/prisma/client";
import { env } from "@/config/env";

// Un único cliente para todo el proceso. Crear un PrismaClient por módulo abre un pool de
// conexiones por cada uno y agota el límite de MariaDB; el síntoma —timeouts intermitentes
// bajo carga— no apunta en absoluto a esta causa, así que conviene no tropezar aquí.
const adapter = new PrismaMariaDb(env.databaseUrl);

export const prisma = new PrismaClient({
  adapter,
  log: env.isProduction ? ["warn", "error"] : ["query", "warn", "error"],
});

export async function disconnectPrisma() {
  await prisma.$disconnect();
}
