import { serve } from '@hono/node-server';
import { createVyoraApp } from './app.js';

const port = Number(process.env.PORT || 3000);
const app = createVyoraApp(() => process.env);

serve({ fetch: app.fetch, port }, (info) => {
  console.log(`vyora-backend listening on http://localhost:${info.port}`);
});
