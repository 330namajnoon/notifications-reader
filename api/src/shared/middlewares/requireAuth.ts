import type { NextFunction, Request, Response } from "express";
import jwt, { type JwtHeader, type SigningKeyCallback } from "jsonwebtoken";
import jwksClient from "jwks-rsa";

import { env } from "@/config/env";

/**
 * Este backend es un resource server: no emite tokens, solo verifica los que emite el
 * auth-server. Basta con su clave pública, así que no hace falta estado compartido ni
 * llamadas de validación en cada petición.
 *
 * jwks-rsa cachea las claves; el `kid` de la cabecera del token dice cuál toca.
 */
const client = jwksClient({
  jwksUri: new URL("/jwks", env.authIssuer).toString(),
  cache: true,
  rateLimit: true,
});

function getKey(header: JwtHeader, callback: SigningKeyCallback) {
  client.getSigningKey(header.kid, (err, key) => {
    if (err || !key) return callback(err ?? new Error("no se ha encontrado la clave de firma"));
    callback(null, key.getPublicKey());
  });
}

// Un healthcheck que exige token no sirve para lo que existe: que un monitor externo o el
// propio PM2 sepan si el proceso está vivo. Conviene mantener esta lista corta y explícita:
// es más seguro tener que añadir una ruta que descubrir media API abierta por un patrón
// demasiado amplio.
const RUTAS_PUBLICAS = ["/health"];

export function requireAuth(req: Request, res: Response, next: NextFunction) {
  if (RUTAS_PUBLICAS.some((ruta) => req.path === ruta || req.path.startsWith(`${ruta}/`))) {
    return next();
  }

  const authHeader = req.headers.authorization;
  const token = authHeader?.startsWith("Bearer ") ? authHeader.slice("Bearer ".length) : null;

  if (!token) {
    res.status(401).json({ error: "Falta el access token" });
    return;
  }

  jwt.verify(
    token,
    getKey,
    {
      issuer: env.authIssuer,
      // El auth-server usa su propio issuer como resource server por defecto
      // (defaultResource), así que audience e issuer coinciden. Ver references/auth-oauth.md.
      audience: env.authIssuer,
      // Lista cerrada a propósito. Aceptar cualquier algoritmo permite presentar un token
      // firmado con HS256 usando como secreto la clave pública —que es pública—, un ataque
      // clásico contra verificadores permisivos. "none" no debe estar nunca aquí.
      algorithms: ["RS256", "PS256", "ES256"],
    },
    (err, decoded) => {
      if (err || !decoded || typeof decoded === "string") {
        res.status(401).json({ error: "Access token inválido" });
        return;
      }

      // Un token del grant client_credentials no tiene cuenta detrás: oidc-provider pone
      // `sub: sub || clientId` (lib/models/formats/jwt.js), así que su `sub` es en realidad
      // el `client_id`. Si es el cliente de confianza configurado (bellatools-service,
      // llamando en nombre del único dueño de esta API — ver auth-server/CLAUDE.md, sección
      // "Client credentials"), se remapea al sub real; cualquier otro client_id cae al caso
      // normal de abajo y usa el sub del token tal cual.
      const clientId = decoded.client_id as string | undefined;
      const esServicioDeConfianza =
        env.serviceTrustedClientId !== "" && clientId === env.serviceTrustedClientId;

      if (esServicioDeConfianza && env.serviceOwnerSub === "") {
        res.status(401).json({ error: "Access token inválido" });
        return;
      }

      req.user = esServicioDeConfianza
        ? { sub: env.serviceOwnerSub }
        : { sub: decoded.sub as string, email: decoded.email as string | undefined };
      next();
    },
  );
}
