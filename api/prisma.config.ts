import "dotenv/config";
import { defineConfig } from "prisma/config";

// Desde Prisma 7 la CLI (migrate, studio, db push) lee la conexión de aquí, no del bloque
// `datasource` del schema. El cliente en tiempo de ejecución la recibe por otra vía distinta:
// el adapter de MariaDB en src/config/prisma.ts.
export default defineConfig({
  schema: "prisma/schema.prisma",
  migrations: {
    path: "prisma/migrations",
  },
  datasource: {
    url: process.env["DATABASE_URL"],
  },
});
