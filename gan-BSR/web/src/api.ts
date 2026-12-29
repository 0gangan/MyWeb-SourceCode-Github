import type { Me, Meta, RoomView } from './types';

export const BASE = import.meta.env.BASE_URL || '/coldher/';
export const API_BASE = `${BASE}api`;

export const assetUrl = (path: string) => `${BASE}${path.replace(/^\/+/, '')}`;

export class ApiError extends Error {
  code: number;
  constructor(code: number, message: string) {
    super(message);
    this.code = code;
    this.name = 'ApiError';
  }
}

interface Envelope<T> {
  code: number;
  message: string;
  data: T;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...init,
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
        ...(init.headers || {}),
      },
    });
  } catch {
    throw new ApiError(-1, '网络似乎断开了，请稍后再试');
  }
  let body: Envelope<T>;
  try {
    body = (await response.json()) as Envelope<T>;
  } catch {
    throw new ApiError(response.status || -1, '服务器返回了无法识别的内容');
  }
  if (!response.ok && body.code === 0) {
    throw new ApiError(response.status, body.message || '请求失败');
  }
  if (body.code !== 0) {
    throw new ApiError(body.code, body.message || '请求失败');
  }
  return body.data;
}

const json = (value: unknown) => JSON.stringify(value);
const codePath = (code: string) => encodeURIComponent(code.trim().toUpperCase());

export const api = {
  meta: () => request<Meta>('/meta'),
  async me(): Promise<Me | null> {
    try {
      return await request<Me>('/me');
    } catch (error) {
      if (error instanceof ApiError && error.code === 401) return null;
      throw error;
    }
  },
  createRoom: (seats: number) =>
    request<RoomView>('/rooms', { method: 'POST', body: json({ seats }) }),
  joinRoom: (code: string) =>
    request<RoomView>('/rooms/join', { method: 'POST', body: json({ code: code.trim().toUpperCase() }) }),
  room: (code: string) => request<RoomView>(`/rooms/${codePath(code)}`),
  addBot: (code: string) =>
    request<RoomView>(`/rooms/${codePath(code)}/bot`, { method: 'POST', body: '{}' }),
  removeBot: (code: string, botId: number) =>
    request<RoomView>(`/rooms/${codePath(code)}/bots/${botId}`, { method: 'DELETE' }),
  start: (code: string) =>
    request<RoomView>(`/rooms/${codePath(code)}/start`, { method: 'POST', body: '{}' }),
  rematch: (code: string) =>
    request<RoomView>(`/rooms/${codePath(code)}/rematch`, { method: 'POST', body: '{}' }),
  action: (code: string, payload: { cardId: string; action: 'FACE_UP' | 'HARMONY' | 'SUSPICION'; targetId?: number }) =>
    request<RoomView>(`/rooms/${codePath(code)}/action`, { method: 'POST', body: json(payload) }),
  prompt: (code: string, promptId: string, answer: Record<string, unknown>) =>
    request<RoomView>(`/rooms/${codePath(code)}/prompt`, { method: 'POST', body: json({ promptId, answer }) }),
  leave: (code: string) =>
    request<{ left: boolean }>(`/rooms/${codePath(code)}/leave`, { method: 'DELETE' }),
};
