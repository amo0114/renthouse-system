import { getToken } from '@/utils/auth';
import { showNotify } from 'vant';
import { useMessageStore } from '@/stores/message';
import { useUserStore } from '@/stores/user';

let socket = null;
let lockReconnect = false;
let reconnectTimer = null;
const processedChatIds = new Set();

// Use the current host but with ws/wss protocol
const getWsUrl = () => {
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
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
      // WebSocket connected
    };
    
    socket.onmessage = (event) => {
      try {
        const msg = JSON.parse(event.data);
        const messageStore = useMessageStore();
        const userStore = useUserStore();
        const myUserId = userStore.userId;
        const type = msg.type;

        const rememberChatId = (id) => {
          if (id === null || id === undefined) return false;
          const key = String(id);
          if (processedChatIds.has(key)) return false;
          processedChatIds.add(key);
          if (processedChatIds.size > 500) {
            const iter = processedChatIds.values();
            for (let i = 0; i < 100; i += 1) {
              const value = iter.next().value;
              if (!value) break;
              processedChatIds.delete(value);
            }
          }
          return true;
        };

        if (type === 'SYS_MESSAGE') {
          const content = msg.data?.content || msg.content;
          if (content) {
            showNotify({
              message: `【通知】${content}`,
              type: 'primary',
              className: 'notify-glass',
              duration: 1500
            });
          }
          messageStore.incrementSys();
          window.dispatchEvent(new CustomEvent('ws-message', { detail: msg }));
          return;
        }

        if (type === 'CHAT_MESSAGE' && msg.data) {
          if (!rememberChatId(msg.data.id)) return;
          if (myUserId && String(msg.data.toUserId) === String(myUserId)) {
            messageStore.incrementChat();
          }
          window.dispatchEvent(new CustomEvent('ws-message', { detail: msg }));
          return;
        }

        if (type === 'CHAT_OFFLINE') {
          const list = msg.data?.messages || [];
          if (!Array.isArray(list) || list.length === 0) return;
          const freshList = list.filter(item => rememberChatId(item?.id));
          if (freshList.length === 0) return;
          if (myUserId) {
            const count = freshList.filter(item => String(item?.toUserId) === String(myUserId)).length;
            if (count > 0) messageStore.incrementChatBy(count);
          } else {
            messageStore.incrementChatBy(freshList.length);
          }
          window.dispatchEvent(new CustomEvent('ws-message', { detail: { ...msg, data: { messages: freshList } } }));
          return;
        }

      } catch (e) {
        console.error('WS message parse error', e);
      }
    };
    
    socket.onclose = () => {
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
  if (reconnectTimer) {
    clearTimeout(reconnectTimer);
    reconnectTimer = null;
  }
  lockReconnect = true; // 防止重连
  if (socket) {
    socket.close();
    socket = null;
  }
  // 清空已处理的聊天ID缓存
  processedChatIds.clear();
};

/**
 * 重置 WebSocket 状态（用于重新登录后初始化）
 */
export const resetWebSocket = () => {
  closeWebSocket();
  lockReconnect = false;
};
