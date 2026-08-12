import path from "node:path";

import { defineConfig } from "vitest/config";

export default defineConfig({
  test: {
    environment: "node",
    globals: true,
    include: ["src/**/*.test.ts"],
    // Sin esto, los tests leerían el .env real de desarrollo y podrían tocar la base de
    // datos de verdad. Los valores no importan: env.ts solo exige que existan y sean válidos.
    env: {
      NODE_ENV: "test",
      DATABASE_URL: "mysql://test:test@localhost:3306/test",
      AUTH_ISSUER: "https://auth.sinul.es",
    },
  },
  resolve: {
    // Vitest no lee los `paths` del tsconfig por su cuenta; hay que repetir el alias aquí o
    // todos los imports con @/ fallarán solo en los tests.
    alias: { "@": path.resolve(__dirname, "src") },
  },
});
