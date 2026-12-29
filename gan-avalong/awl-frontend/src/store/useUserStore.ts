import { create } from 'zustand';
import { api } from '../api';
import type { User } from '../types';

interface UserState {
  user: User | null;
  /** 是否已经向 /api/sys/auth/me 探过一次登录态 */
  checked: boolean;
  refresh: () => Promise<void>;
  logout: () => Promise<void>;
}

export const useUserStore = create<UserState>((set) => ({
  user: null,
  checked: false,
  refresh: async () => {
    try {
      const res = await api.sysMe();
      set({ user: res.data, checked: true });
    } catch {
      set({ user: null, checked: true });
    }
  },
  logout: async () => {
    try {
      await api.sysLogout();
    } catch {
      // 清 cookie 失败也当作已退出
    }
    set({ user: null, checked: true });
  },
}));
