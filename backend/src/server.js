require('dotenv').config();

const app = require('./app');
const db = require('./config/db');
const messagingService = require('./services/messagingService');
const { attachChatSocketServer, closeChatSocketServer } = require('./realtime/chatSocketServer');

const PORT = Number(process.env.PORT || 3000);
const HOST = process.env.HOST || '0.0.0.0';

const server = app.listen(PORT, HOST, () => {
  console.log(`ServiceLink Express API listening on http://${HOST}:${PORT}`);
});
attachChatSocketServer(server, messagingService);

async function shutdown(signal) {
  console.log(`[${signal}] Closing ServiceLink Express API...`);
  closeChatSocketServer();

  server.close(async (serverErr) => {
    if (serverErr) {
      console.error('[shutdown] HTTP server close failed:', serverErr.message);
    }

    try {
      await db.closePool();
      console.log('[shutdown] PostgreSQL pool closed.');
      process.exit(serverErr ? 1 : 0);
    } catch (poolErr) {
      console.error('[shutdown] PostgreSQL pool close failed:', poolErr.message);
      process.exit(1);
    }
  });
}

process.on('SIGINT', () => shutdown('SIGINT'));
process.on('SIGTERM', () => shutdown('SIGTERM'));
