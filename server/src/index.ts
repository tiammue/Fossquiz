import { createFossquizServer } from './app.js';
import { loadConfig } from './config.js';

const config = loadConfig();
const { app, auth } = createFossquizServer(config);

const server = app.listen(config.port, config.host, () => {
  console.log('');
  console.log('==============================================================');
  console.log(`  Fossquiz Sync Server & PWA running on http://${config.host}:${config.port}`);
  console.log(`  Database : ${config.dbPath}`);
  console.log(`  Password : ${auth.isPasswordConfigured() ? 'Configured' : 'Not set yet (set on first PWA visit or via FOSSQUIZ_PASSWORD)'}`);
  console.log(`  SyncToken: ${auth.getSyncToken()}`);
  console.log('==============================================================');
  console.log('');
});

function shutdown() {
  server.close(() => process.exit(0));
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
