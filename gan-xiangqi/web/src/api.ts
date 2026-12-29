import type {
  ApiResult,
  User,
  XiangqiAiInfo,
  XiangqiGameVO,
  XiangqiLegalMoveVO,
  XiangqiRoomVO,
} from './types';

const API_BASE = `${import.meta.env.BASE_URL}api`;
const SYS_BASE = '/api/sys';

export class ApiError extends Error {
  status: number;
  code: number;

  constructor(message: string, status = 0, code = 0) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
  }
}

async function requestAt<T>(base: string, path: string, options: RequestInit = {}): Promise<T> {
  let res: Response;
  try {
    res = await fetch(`${base}${path}`, {
      credentials: 'same-origin',
      ...options,
      headers: {
        ...(options.body !== undefined ? { 'Content-Type': 'application/json' } : {}),
        ...(options.headers ?? {}),
      },
    });
  } catch {
    throw new ApiError('网络异常，请检查连接后重试');
  }

  let body: unknown = null;
  try {
    body = await res.json();
  } catch {
    // 非 JSON 响应按 HTTP 状态处理
  }
  if (!res.ok) {
    const message = (body as { message?: string } | null)?.message;
    throw new ApiError(
      res.status === 401 ? '登录状态已失效，请重新登录' : (message || `请求失败（${res.status}）`),
      res.status,
    );
  }
  return body as T;
}

function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  return requestAt(API_BASE, path, options);
}

function sysRequest<T>(path: string, options: RequestInit = {}): Promise<T> {
  return requestAt(SYS_BASE, path, options);
}

export const api = {
  // ===== 全站账号服务（JWT HttpOnly cookie，Path=/）=====
  sysMe() {
    return sysRequest<User>('/auth/me');
  },
  sysLogout() {
    return sysRequest<{ ok: boolean }>('/auth/logout', { method: 'POST' });
  },

  // ===== 中国象棋房间（当前用户由服务端从 sys JWT 解析）=====
  createRoom() {
    return request<ApiResult<XiangqiRoomVO>>('/room/create', { method: 'POST' });
  },
  joinRoom(roomCode: string) {
    return request<ApiResult<XiangqiRoomVO>>('/room/join', {
      method: 'POST',
      body: JSON.stringify({ roomCode }),
    });
  },
  getRoom(roomCode: string) {
    return request<ApiResult<XiangqiRoomVO>>(`/room/${roomCode}`);
  },
  leaveRoom(roomCode: string) {
    return request<ApiResult<XiangqiRoomVO>>('/room/leave', {
      method: 'POST',
      body: JSON.stringify({ roomCode }),
    });
  },

  // ===== 中国象棋对局 =====
  startGame(roomId: number) {
    return request<ApiResult<XiangqiGameVO>>('/game/start', {
      method: 'POST',
      body: JSON.stringify({ roomId }),
    });
  },
  getGame(gameId: number) {
    return request<ApiResult<XiangqiGameVO>>(`/game/${gameId}`);
  },
  move(gameId: number, move: Pick<XiangqiLegalMoveVO, 'fromRow' | 'fromCol' | 'toRow' | 'toCol'>) {
    return request<ApiResult<XiangqiGameVO>>(`/game/${gameId}/move`, {
      method: 'POST',
      body: JSON.stringify(move),
    });
  },
  resign(gameId: number) {
    return request<ApiResult<XiangqiGameVO>>(`/game/${gameId}/resign`, { method: 'POST' });
  },
  // 悔棋：申请 → 对手同意/拒绝；申请人也可在回应前撤销。棋局与棋谱只在后端同意后悔退。
  requestUndo(gameId: number) {
    return request<ApiResult<XiangqiGameVO>>(`/game/${gameId}/undo/request`, { method: 'POST' });
  },
  respondUndo(gameId: number, accept: boolean) {
    return request<ApiResult<XiangqiGameVO>>(`/game/${gameId}/undo/respond`, {
      method: 'POST',
      body: JSON.stringify({ accept }),
    });
  },
  cancelUndo(gameId: number) {
    return request<ApiResult<XiangqiGameVO>>(`/game/${gameId}/undo/cancel`, { method: 'POST' });
  },

  // ===== AI小淦 AI 棋手（LangChain4j；创建者执红，AI 执黑）=====
  getAiInfo() {
    return request<ApiResult<XiangqiAiInfo>>('/ai/info');
  },
  createAiGame(level: string) {
    return request<ApiResult<XiangqiGameVO>>('/ai/games', {
      method: 'POST',
      body: JSON.stringify({ level }),
    });
  },
};

export function errorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError) {
    return err.message;
  }
  if (err instanceof Error && err.message) {
    return err.message;
  }
  return fallback;
}
