export interface CardMeta {
  type: string;
  name: string;
  mp: number;
  priority: number;
  copies: number;
  skill: string;
  winCondition: string;
  image: string;
}

export interface Meta {
  cards: CardMeta[];
  targets: Record<string, number>;
  handSizes: Record<string, number>;
  deckTotals: Record<string, number>;
  copiesBySeats: Record<string, Record<string, number>>;
  seats: number[];
  targetCard: { name: string; image: string; note: string };
}

export interface Me {
  id: number;
  username: string;
  role?: string;
}

export interface CardInstance {
  id: string;
  type: string;
  name: string;
  mp: number;
  priority: number;
  skill: string;
  winCondition: string;
  image: string;
}

export interface PlayerView {
  id: number;
  name: string;
  seat: number;
  isBot: boolean;
  isHost: boolean;
  isYou: boolean;
  handCount: number;
  locked: boolean;
  isCurrent: boolean;
  played: CardInstance[];
  suspicionCount: number;
  hand?: CardInstance[];
}

export interface PromptView {
  id: string;
  kind: string;
  title: string;
  text: string;
  data: any;
}

export interface LogEntry {
  seq: number;
  round: number;
  kind: string;
  text: string;
}

export interface NoteEntry {
  seq: number;
  round: number;
  text: string;
}

export interface RevealedCard extends CardInstance {
  ownerId: number;
  ownerName: string;
  ownerSeat: number;
}

export interface SuspicionResult {
  playerId: number;
  name: string;
  seat: number;
  total: number;
  detained: boolean;
  cards: RevealedCard[];
}

export interface IdentityReveal {
  playerId: number;
  name: string;
  seat: number;
  bot: boolean;
  type: string;
  nameCard: string;
  mp: number;
  priority: number;
  winCondition: string;
  image: string;
  detained: boolean;
  winner: boolean;
}

export interface GameResult {
  target: number;
  harmonyTotal: number;
  harmonySuccess: boolean;
  harmonyCards: RevealedCard[];
  suspicion: SuspicionResult[];
  detainedIds: number[];
  winnerIds: number[];
  winningPriority: number | null;
  explanation: string;
  identities: IdentityReveal[];
}

export interface RoomView {
  code: string;
  version: number;
  status: 'waiting' | 'playing' | 'finished';
  seats: number;
  target: number;
  hostId: number;
  serverTime: number;
  round: number;
  you: { id: number; name: string; isHost: boolean };
  isHost: boolean;
  players: PlayerView[];
  currentPlayerId: number | null;
  canAct: boolean;
  canStart: boolean;
  canAddBot: boolean;
  prompt: PromptView | null;
  waitingForOthers: boolean;
  waitingText: string | null;
  harmonyCount: number;
  harmony: { ownerName: string; ownerSeat: number }[];
  logs: LogEntry[];
  notes: NoteEntry[];
  result: GameResult | null;
}
