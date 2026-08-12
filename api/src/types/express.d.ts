// Añade `req.user` al tipo Request de Express, que es donde requireAuth deja los datos del
// token verificado. Sin esta aumentación habría que hacer un cast en cada controller.
declare global {
  namespace Express {
    interface UserPayload {
      sub: string;
      email?: string;
    }

    interface Request {
      user?: UserPayload;
    }
  }
}

export {};
