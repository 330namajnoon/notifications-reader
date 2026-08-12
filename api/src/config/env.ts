import "dotenv/config";
import { z } from "zod";

// Validar el entorno al importar este módulo convierte un fallo difuso y tardío en un fallo
// inmediato con nombre. Bajo PM2 eso es un error visible en los logs al arrancar, en lugar
// de un servicio que parece sano y solo falla en la ruta que usa la variable que falta.
const envSchema = z.object({
  NODE_ENV: z.enum(["development", "test", "production"]).default("development"),
  PORT: z.coerce.number().int().positive().default(4301),

  // Carpeta servida como estática. Importa fijarla: el constructor de Server hace
  // express.static(direction), y con "./" se serviría el proyecto entero por HTTP.
  STATIC_DIR: z.string().default("./public"),

  DATABASE_URL: z.string().min(1, "hace falta la cadena de conexión a MariaDB"),

  // El auth-server usa su propio issuer como resource server por defecto, así que el
  // audience a verificar coincide con el issuer. Ver references/auth-oauth.md del skill.
  AUTH_ISSUER: z.string().url().default("https://auth.sinul.es"),

  // Cliente de confianza que llama con el grant client_credentials (sin usuario detrás) del
  // auth-server, en nombre del único dueño de esta API. Ambos vacíos por defecto = la vía de
  // confianza queda desactivada y solo valen los tokens de login normales. Ver requireAuth.ts.
  SERVICE_TRUSTED_CLIENT_ID: z.string().default(""),
  SERVICE_OWNER_SUB: z.string().default(""),

  CORS_ORIGINS: z
    .string()
    .default("")
    .transform((valor) => valor.split(",").map((o) => o.trim()).filter(Boolean)),
});

const parsed = envSchema.safeParse(process.env);

if (!parsed.success) {
  const detalle = parsed.error.issues
    .map((issue) => `  - ${issue.path.join(".")}: ${issue.message}`)
    .join("\n");
  throw new Error(`Variables de entorno inválidas o ausentes:\n${detalle}\n\nRevisa tu .env`);
}

export const env = {
  nodeEnv: parsed.data.NODE_ENV,
  isProduction: parsed.data.NODE_ENV === "production",
  port: parsed.data.PORT,
  staticDir: parsed.data.STATIC_DIR,
  databaseUrl: parsed.data.DATABASE_URL,
  authIssuer: parsed.data.AUTH_ISSUER,
  serviceTrustedClientId: parsed.data.SERVICE_TRUSTED_CLIENT_ID,
  serviceOwnerSub: parsed.data.SERVICE_OWNER_SUB,
  corsOrigins: parsed.data.CORS_ORIGINS,
} as const;
