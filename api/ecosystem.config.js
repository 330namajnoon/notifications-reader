require("dotenv").config();

// Dos aplicaciones porque tienen ciclos distintos: la de producción necesita build previo y
// no debe recargarse sola; la de desarrollo tiene que recargar al guardar y no pasa por tsc.
//
// El watch de desarrollo lo hace **PM2** (`watch: ["src"]`), y tsx actúa solo de intérprete
// para compilar TypeScript al vuelo. Es importante no usar además `tsx watch`: con los dos
// vigilando, cada reinicio de uno dispara al otro y el proceso entra en un bucle.
// `ignore_watch` es imprescindible — sin él, PM2 vigila también dist/ y logs/, y los propios
// logs del arranque provocan el siguiente reinicio.
const env = {
  NODE_ENV: process.env.NODE_ENV || "development",
  PORT: process.env.PORT || 4301,
  STATIC_DIR: process.env.STATIC_DIR || "./public",
  DATABASE_URL: process.env.DATABASE_URL || "",
  AUTH_ISSUER: process.env.AUTH_ISSUER || "https://auth.sinul.es",
  CORS_ORIGINS: process.env.CORS_ORIGINS || "",
};

module.exports = {
  apps: [
    {
      name: "notifications-reader-api",
      script: "dist/index.js",
      cwd: __dirname,
      instances: 1,
      exec_mode: "fork",
      watch: false,
      autorestart: true,
      max_memory_restart: "300M",
      env,
      env_production: { ...env, NODE_ENV: "production" },
      out_file: "./logs/out.log",
      error_file: "./logs/error.log",
      merge_logs: true,
      time: true,
    },
    {
      name: "notifications-reader-api-dev",
      script: "src/index.ts",
      cwd: __dirname,
      // tsx solo como intérprete (compila TS al vuelo). El watch lo lleva PM2.
      interpreter: "node_modules/.bin/tsx",
      instances: 1,
      exec_mode: "fork",
      watch: ["src"],
      ignore_watch: ["node_modules", "dist", "logs", "public", "src/generated"],
      autorestart: true,
      env: { ...env, NODE_ENV: "development" },
      out_file: "./logs/dev-out.log",
      error_file: "./logs/dev-error.log",
      merge_logs: true,
      time: true,
    },
  ],
};
