import { create } from 'zustand';
import type { GameVO, NightInfo } from '../types';

export interface GameOverData {
  winner: string;
  reason: string;
  players: Array<{
    seat: number;
    userId: number;
    nickname: string;
    role: string;
    roleName: string;
    faction: string;
  }>;
}

interface GameState {
  game: GameVO | null;
  nightInfo: NightInfo | null;
  gameOver: GameOverData | null;
  setGame: (game: GameVO | null) => void;
  setNightInfo: (info: NightInfo | null) => void;
  setGameOver: (data: GameOverData | null) => void;
  reset: () => void;
}

export const useGameStore = create<GameState>((set) => ({
  game: null,
  nightInfo: null,
  gameOver: null,
  setGame: (game) => set({ game }),
  setNightInfo: (nightInfo) => set({ nightInfo }),
  setGameOver: (gameOver) => set({ gameOver }),
  reset: () => set({ game: null, nightInfo: null, gameOver: null }),
}));
