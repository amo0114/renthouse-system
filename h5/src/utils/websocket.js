import { getToken } from '@/utils/auth';
import { showToast } from 'vant';

let socket = null;
let lockReconnect = false;
let reconnectTimer = null;

// Use the current host but with ws/wss protocol
const getWsUrl = () => {
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  // If running in development with proxy, we might need adjustments, 
  // but assuming the proxy forwards /ws or we use the backend host directly.
  // For now, let's assume relative path works if proxy is set up, or absolute if not.
  // Ideally, it should be configurable. 
  // Given the backend context, let's try to infer from window.location or use a fixed one if provided.
  // Since we don't have a global config for WS URL, we construct it.
  // Backend is likely on port 8080 or behind Nginx. 
  // If we are on localhost:5173 (Vite), we need to connect to backend.
  // Let's assume the API base URL logic applies here too.
  
  // A safe bet for development:
  // If in dev mode, usually we proxy /api. If /ws is also proxied, we can use window.location.host.
  // If not proxied, we might need the backend URL.
  
  const host = window.location.host; 
  // If dev environment and using proxy (common in Vite)
  return `${protocol}//${host}/ws/notify`;
};

export const initWebSocket = () => {
  if (socket) return;
  
  const token = getToken();
  if (!token) return;

  const wsUrl = `${getWsUrl()}?token=${token}`;
  
  try {
    socket = new WebSocket(wsUrl);
    
    socket.onopen = () => {
      console.log('WS connected');
      // Heartbeat could be implemented here
    };
    
    socket.onmessage = (event) => {
      try {
        const msg = JSON.parse(event.data);
        // Handle notification
        // 1. Toast
        // The structure is { type: "SYS_MESSAGE", data: { content: "...", ... }, ts: ... }
        // Or if payload is just string? No, backend wraps it.
        const content = msg.data?.content || msg.content;
        
        if (content) {
          showToast(content);
        }
        // 2. Update badge (using a store or event bus)
        // For simplicity, we can dispatch a custom event
        window.dispatchEvent(new CustomEvent('ws-message', { detail: msg }));
        
      } catch (e) {
        console.error('WS message parse error', e);
      }
    };
    
    socket.onclose = () => {
      console.log('WS closed');
      socket = null;
      reconnect();
    };
    
    socket.onerror = (e) => {
      console.error('WS error', e);
      socket = null;
      reconnect();
    };
    
  } catch (e) {
    console.error('WS init error', e);
    reconnect();
  }
};

const reconnect = () => {
  if (lockReconnect) return;
  lockReconnect = true;
  
  if (reconnectTimer) clearTimeout(reconnectTimer);
  
  reconnectTimer = setTimeout(() => {
    initWebSocket();
    lockReconnect = false;
  }, 3000);
};

export const closeWebSocket = () => {
  if (socket) {
    socket.close();
    socket = null;
  }
};
