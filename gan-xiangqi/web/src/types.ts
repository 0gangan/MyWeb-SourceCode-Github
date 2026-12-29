export interface ApiResult<T> {
  code: number;
  message: string;
  data: T;
}

/** sys 共享用户视图（独立 gansys 库，经 /api/sys/auth/me 返回） */
export interface User {
  id: number;
  username: string;
  avatar: string | null;
  role: string;
  createdAt: string;
}

export type XiangqiSide = 'RED' | 'BLACK';

export type XiangqiGameStatus = 'PLAYING' | 'RED_WIN' | 'BLACK_WIN' | 'DRAW';

export interface RoomPlayerVO {
  userId: number;
  nickname: string;
  seat: number;
}

export interface XiangqiRoomVO {
  roomId: number;
  roomCode: string;
  hostId: number;
  /** 0 等待 1 对局中 2 已结束 */
  status: number;
  playerCount: number;
  maxPlayers: number;
  gameId: number | null;
  /** seat=0 红方、seat=1 黑方 */
  players: RoomPlayerVO[];
}

export interface XiangqiPlayerVO {
  userId: number;
  nickname: string;
  side: XiangqiSide;
}

export interface XiangqiLegalMoveVO {
  fromRow: number;
  fromCol: number;
  toRow: number;
  toCol: number;
  piece: string;
  captured: string | null;
}

export interface XiangqiMoveVO {
  moveNo: number;
  userId: number;
  side: XiangqiSide;
  piece: string;
  captured: string | null;
  fromRow: number;
  fromCol: number;
  toRow: number;
  toCol: number;
  notation: string;
}

/** 待对手回应的悔棋申请（由后端持久化并在 GAME_UPDATE 中广播） */
export interface XiangqiUndoRequestVO {
  userId: number;
  nickname: string;
  side: XiangqiSide;
  /** 同意后撤回的半回合数：1=申请人最近一步；2=连同对方随后的一步应招 */
  undoPlies: number;
}

export interface XiangqiGameVO {
  gameId: number;
  roomId: number;
  roomCode: string;
  status: XiangqiGameStatus;
  sideToMove: XiangqiSide;
  /** 10 行，每行 9 个字符；'0' 为空位 */
  board: string[];
  redPlayer: XiangqiPlayerVO;
  blackPlayer: XiangqiPlayerVO;
  winnerSide: XiangqiSide | null;
  winnerUserId: number | null;
  resultReason: string | null;
  inCheck: boolean;
  moveCount: number;
  noCapturePlies: number;
  lastMove: XiangqiMoveVO | null;
  moves: XiangqiMoveVO[];
  legalMoves: XiangqiLegalMoveVO[];
  undoRequest: XiangqiUndoRequestVO | null;
}

export type XiangqiAiLevelCode = 'BEGINNER' | 'INTERMEDIATE' | 'MASTER';

export interface XiangqiAiLevel {
  code: XiangqiAiLevelCode | string;
  label: string;
  nickname: string;
  userId: number;
  description: string;
}

/** AI小淦棋手能力（不包含任何密钥或上游地址） */
export interface XiangqiAiInfo {
  llmAvailable: boolean;
  llmEnabled: boolean;
  mode: string;
  provider: string;
  model: string;
  message: string;
  levels: XiangqiAiLevel[];
}
