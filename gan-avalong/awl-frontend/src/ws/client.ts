import { Client } from '@stomp/stompjs';
import type { GameMessage } from '../types';

type MessageHandler = (msg: GameMessage) => void;

let client: Client | null = null;
const handlers = new Set<MessageHandler>();
const destinations = new Set<string>();

// 私聊频道：夜间身份、湖中仙女等定向消息
const PRIVATE_DEST = '/user/queue/private';

function doSubscribe(dest: string) {
  client?.subscribe(dest, (frame) => {
    try {
      const msg = JSON.parse(frame.body) as GameMessage;
      handlers.forEach((h) => h(msg));
    } catch {
      // 忽略无法解析的帧
    }
  });
}

export function connectWs() {
  if (client) {
    client.deactivate();
  }
  client = new Client({
    // 登录态走 sys JWT HttpOnly cookie（同源自动携带），不再通过 ?userId= 自报身份
    brokerURL: `${window.location.protocol === 'https:' ? 'wss' : 'ws'}://${window.location.host}/ws`,
    reconnectDelay: 5000,
  });

  client.onConnect = () => {
    doSubscribe(PRIVATE_DEST);
    destinations.forEach((dest) => doSubscribe(dest));
  };

  client.activate();
}

export function subscribeDestination(dest: string) {
  destinations.add(dest);
  if (client?.connected) {
    doSubscribe(dest);
  }
}

export function unsubscribeDestination(dest: string) {
  destinations.delete(dest);
}

export function onMessage(handler: MessageHandler): () => void {
  handlers.add(handler);
  return () => {
    handlers.delete(handler);
  };
}

export function sendGameAction(gameId: number, action: string, body: unknown) {
  client?.publish({
    destination: `/app/game/${gameId}/${action}`,
    body: JSON.stringify(body),
  });
}

// WebRTC 语音信令（offer/answer/ice）
export function sendWebRtcSignal(action: 'offer' | 'answer' | 'ice', body: unknown) {
  client?.publish({
    destination: `/app/webrtc/${action}`,
    body: JSON.stringify(body),
  });
}

export function disconnectWs() {
  client?.deactivate();
  client = null;
  destinations.clear();
}
