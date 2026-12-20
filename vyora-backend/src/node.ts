import { serve } from '@hono/node-server';
import { createVyoraApp } from './app.js';

const port = Number(process.env.SERVER_PORT || process.env.PORT || 3000);
const hostname = '0.0.0.0';
const app = createVyoraApp(() => process.env);

serve({ fetch: app.fetch, port, hostname }, (info) => {
  console.log(`vyora-backend listening on http://${hostname}:${info.port}`);
});
