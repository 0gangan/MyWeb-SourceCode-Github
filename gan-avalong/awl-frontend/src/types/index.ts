// 与后端 DTO 对齐的类型定义

export interface ApiResult<T> {
  code: number;
  message: string;
  data: T;
}

/** sys 共享用户视图（ganlive users） */
export interface User {
  id: number;
  username: string;
  avatar: string | null;
  role: string;
  createdAt: string;
}

export interface PlayerVO {
  userId: number;
  nickname: string;
  seat: number;
  role: string | null;
  faction: string | null;
}

export interface RoomVO {
  roomId: number;
  roomCode: string;
  hostId: number;
  status: number; // 0等待 1游戏中 2已结束
  playerCount: number;
  maxPlayers: number;
  players: PlayerVO[];
}

export interface QuestRecordVO {
  round: number;
  seats: number[];
  successCount: number;
  failCount: number;
  success: boolean;
}

export interface GameVO {
  gameId: number;
  roomId: number;
  phase: string;
  roundNo: number;
  goodWins: number;
  evilWins: number;
  leaderSeat: number;
  currentTeam: number[];
  winner: string | null;
  players: PlayerVO[];
  questResults: (boolean | null)[];
  questHistory: QuestRecordVO[];
}

export interface GameHistory {
  id: number;
  gameId: number;
  userId: number;
  role: string;
  faction: string;
  result: string; // win / lose
  assassinKilledMerlin: number;
  createdAt: string;
}

// 后端角色枚举（enum name）
export type RoleKey =
  | 'MERLIN'
  | 'PERCIVAL'
  | 'SERVANT'
  | 'MORGANA'
  | 'ASSASSIN'
  | 'MORDRED'
  | 'OBERON';

export type FactionKey = 'GOOD' | 'EVIL';

// 对局阶段
export type GamePhase =
  | 'WAITING'
  | 'NIGHT'
  | 'PROPOSE'
  | 'TEAM_VOTE'
  | 'QUEST'
  | 'ASSASSIN'
  | 'FINISHED';

// WebSocket 消息
export interface GameMessage {
  type: string;
  gameId: number | null;
  roomCode: string | null;
  data: unknown;
}

// 夜间身份信息
export interface VisiblePlayer {
  seat: number;
  userId: number;
  nickname: string;
  role: RoleKey;
  roleName: string;
  faction: FactionKey;
}

export interface NightInfo {
  role: RoleKey;
  roleName: string;
  faction: FactionKey;
  visibleSeats: number[];
  visiblePlayers: VisiblePlayer[];
}
