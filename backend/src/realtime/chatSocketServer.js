const jwt = require('jsonwebtoken');
const db = require('../config/db');
const { getJwtSecret } = require('../middleware/auth');

const rooms = new Map(); // conversationId -> Set<WebSocket>
let activeWss = null;

function joinRoom(conversationId, ws) {
  const key = String(conversationId);
  if (!rooms.has(key)) {
    rooms.set(key, new Set());
  }
  rooms.get(key).add(ws);
  ws.joinedRooms.add(key);
}

function leaveRoom(conversationId, ws) {
  const key = String(conversationId);
  const set = rooms.get(key);
  if (set) {
    set.delete(ws);
    if (set.size === 0) {
      rooms.delete(key);
    }
  }
  ws.joinedRooms.delete(key);
}

function leaveAllRooms(ws) {
  for (const roomId of [...ws.joinedRooms]) {
    leaveRoom(roomId, ws);
  }
}

function broadcastToConversation(conversationId, event) {
  const set = rooms.get(String(conversationId));
  if (!set || set.size === 0) {
    return;
  }
  const payload = JSON.stringify(event);
  for (const client of set) {
    if (client.readyState === 1) {
      client.send(payload);
    }
  }
}

function extractTokenFromRequest(req) {
  const authHeader = String(req.headers?.authorization || '');
  if (authHeader.startsWith('Bearer ')) {
    return authHeader.slice('Bearer '.length).trim();
  }
  try {
    const url = new URL(req.url || '/', 'http://localhost');
    const queryToken = url.searchParams.get('token');
    return queryToken ? queryToken.trim() : '';
  } catch (err) {
    return '';
  }
}

async function authenticateSocketRequest(req) {
  const token = extractTokenFromRequest(req);
  if (!token) {
    return null;
  }
  const decoded = jwt.verify(token, getJwtSecret());
  const { rows } = await db.query(
    `SELECT id, full_name, role, is_active
     FROM users
     WHERE id = $1`,
    [decoded.sub]
  );
  if (!rows || rows.length === 0) {
    return null;
  }
  const user = rows[0];
  if (!user.is_active) {
    return null;
  }
  if (user.role !== 'customer' && user.role !== 'provider') {
    return null;
  }
  return {
    id: String(user.id),
    full_name: user.full_name || '',
    role: user.role,
  };
}

function attachChatSocketServer(httpServer, messagingService) {
  const { WebSocketServer } = require('ws');
  const wss = new WebSocketServer({ noServer: true });
  activeWss = wss;

  httpServer.on('upgrade', async (req, socket, head) => {
    let pathname = '';
    try {
      pathname = new URL(req.url || '/', 'http://localhost').pathname;
    } catch (err) {
      socket.destroy();
      return;
    }

    if (pathname !== '/ws/chat') {
      return;
    }

    try {
      const user = await authenticateSocketRequest(req);
      if (!user) {
        socket.write('HTTP/1.1 401 Unauthorized\r\n\r\n');
        socket.destroy();
        return;
      }

      wss.handleUpgrade(req, socket, head, (ws) => {
        ws.user = user;
        ws.joinedRooms = new Set();
        wss.emit('connection', ws, req);
      });
    } catch (err) {
      socket.write('HTTP/1.1 401 Unauthorized\r\n\r\n');
      socket.destroy();
    }
  });

  wss.on('connection', (ws) => {
    ws.send(JSON.stringify({ type: 'connected', user_id: ws.user.id }));

    ws.on('message', async (raw) => {
      let frame;
      try {
        frame = JSON.parse(String(raw || ''));
      } catch (err) {
        ws.send(JSON.stringify({ type: 'error', message: 'Invalid JSON message frame.' }));
        return;
      }

      if (!frame || typeof frame !== 'object') {
        ws.send(JSON.stringify({ type: 'error', message: 'Invalid frame.' }));
        return;
      }

      try {
        if (frame.type === 'ping') {
          ws.send(JSON.stringify({ type: 'pong' }));
          return;
        }

        if (frame.type === 'join') {
          await messagingService.getAuthorizedConversation(frame.conversation_id, ws.user.id);
          joinRoom(frame.conversation_id, ws);
          ws.send(JSON.stringify({ type: 'joined', conversation_id: String(frame.conversation_id) }));
          return;
        }

        if (frame.type === 'leave') {
          leaveRoom(frame.conversation_id, ws);
          ws.send(JSON.stringify({ type: 'left', conversation_id: String(frame.conversation_id) }));
          return;
        }

        if (frame.type === 'send_message') {
          const message = await messagingService.sendMessage({
            conversationId: frame.conversation_id,
            senderId: ws.user.id,
            messageText: frame.message_text,
          });
          if (!ws.joinedRooms.has(String(frame.conversation_id))) {
            joinRoom(frame.conversation_id, ws);
          }
          ws.send(JSON.stringify({ type: 'message_ack', message }));
          return;
        }

        if (frame.type === 'mark_read') {
          await messagingService.markConversationRead(frame.conversation_id, ws.user.id);
          ws.send(JSON.stringify({ type: 'read_ack', conversation_id: String(frame.conversation_id) }));
        }
      } catch (err) {
        ws.send(
          JSON.stringify({
            type: 'error',
            status: err.statusCode || 400,
            message: err.message || 'WebSocket operation failed.',
          })
        );
      }
    });

    ws.on('close', () => {
      leaveAllRooms(ws);
    });
  });

  return wss;
}

function closeChatSocketServer() {
  rooms.clear();
  if (activeWss) {
    activeWss.close();
    activeWss = null;
  }
}

module.exports = {
  attachChatSocketServer,
  closeChatSocketServer,
  broadcastToConversation,
  authenticateSocketRequest,
  joinRoom,
  leaveRoom,
};
