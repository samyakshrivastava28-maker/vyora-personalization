import { createVyoraApp } from '../../src/app.js';

const app = createVyoraApp(() => process.env);

export default async (req: Request): Promise<Response> => {
  return app.fetch(req);
};
