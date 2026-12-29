import { create } from 'zustand';
import type { RoomVO } from '../types';

interface RoomState {
  room: RoomVO | null;
  setRoom: (room: RoomVO | null) => void;
}

export const useRoomStore = create<RoomState>((set) => ({
  room: null,
  setRoom: (room) => set({ room }),
}));
