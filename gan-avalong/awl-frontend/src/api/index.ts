import axios from 'axios';
import type {
  ApiResult,
  User,
  RoomVO,
  GameVO,
  GameHistory,
  NightInfo,
} from '../types';

// 阿瓦隆业务接口（开发环境经 Vite 代理转发到后端 8080）
const http = axios.create({
  baseURL: '/api',
  timeout: 10000,
});

// 全站账号服务统一挂在 /api/sys，不在阿瓦隆后端里。
const sysHttp = axios.create({
  baseURL: '/api/sys',
  timeout: 10000,
});

export const api = {
  // ===== 全站账号服务（JWT HttpOnly cookie）=====
  sysMe() {
    return sysHttp.get<User>('/auth/me');
  },
  sysLogout() {
    return sysHttp.post('/auth/logout');
  },

  // 房间（当前用户由服务端从 JWT 会话解析）
  createRoom(maxPlayers = 10) {
    return http.post<ApiResult<RoomVO>>('/room/create', { maxPlayers });
  },
  joinRoom(roomCode: string) {
    return http.post<ApiResult<RoomVO>>('/room/join', { roomCode });
  },
  getRoom(roomCode: string) {
    return http.get<ApiResult<RoomVO>>(`/room/${roomCode}`);
  },
  leaveRoom(roomCode: string) {
    return http.post<ApiResult<RoomVO>>('/room/leave', { roomCode });
  },

  // 对局（当前用户由服务端从 JWT 会话解析）
  startGame(roomId: number) {
    return http.post<ApiResult<GameVO>>('/game/start', { roomId });
  },
  getGame(gameId: number) {
    return http.get<ApiResult<GameVO>>(`/game/${gameId}`);
  },
  getResult(gameId: number) {
    return http.get<ApiResult<GameVO>>(`/game/${gameId}/result`);
  },
  getNight(gameId: number) {
    return http.get<ApiResult<NightInfo>>(`/game/${gameId}/night`);
  },
  getHistory() {
    return http.get<ApiResult<GameHistory[]>>('/game/history');
  },
};
