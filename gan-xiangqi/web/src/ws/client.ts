import { Client, type StompSubscription } from '@stomp/stompjs';
import type { XiangqiGameVO, XiangqiRoomVO } from '../types';

export interface XqMessage {
  type: string;
  gameId: number | null;
  roomCode: string | null;
  data: unknown;
}

type MessageHandler = (msg: XqMessage) => void;

let client: Client | null = null;
const handlers = new Set<MessageHandler>();
const destinations = new Set<string>();
const subscriptions = new Map<string, StompSubscription>();

function doSubscribe(dest: string) {
  if (!client?.connected || subscriptions.has(dest)) return;
  const sub = client.subscribe(dest, (frame) => {
    try {
      const msg = JSON.parse(frame.body) as XqMessage;
      handlers.forEach((h) => h(msg));
    } catch {
      // 忽略无法解析的帧
    }
  });
  subscriptions.set(dest, sub);
}

export function connectWs() {
  if (client) {
    void client.deactivate();
  }
  subscriptions.clear();
  const wsBase = `${window.location.protocol === 'https:' ? 'wss' : 'ws'}://${window.location.host}${import.meta.env.BASE_URL}ws`;
  client = new Client({
    // 登录态走 sys JWT HttpOnly cookie（同源自动携带）
    brokerURL: wsBase,
    reconnectDelay: 4000,
  });
  client.onConnect = () => {
    subscriptions.clear();
    destinations.forEach(doSubscribe);
  };
  client.activate();
}

export function subscribeDestination(dest: string) {
  destinations.add(dest);
  doSubscribe(dest);
}

export function onMessage(handler: MessageHandler): () => void {
  handlers.add(handler);
  return () => {
    handlers.delete(handler);
  };
}

export function disconnectWs() {
  const current = client;
  client = null;
  destinations.clear();
  subscriptions.clear();
  if (current) {
    void current.deactivate();
  }
}

export function roomTopic(roomCode: string) {
  return `/topic/xq/room/${roomCode}`;
}

export function gameTopic(gameId: number) {
  return `/topic/xq/game/${gameId}`;
}

/** 仅用于类型收窄的辅助函数 */
export function asRoomVO(data: unknown): XiangqiRoomVO | null {
  const room = data as XiangqiRoomVO | null;
  return room && Array.isArray(room.players) ? room : null;
}

export function asGameVO(data: unknown): XiangqiGameVO | null {
  const game = data as XiangqiGameVO | null;
  return game && Array.isArray(game.board) && Array.isArray(game.moves) ? game : null;
}
