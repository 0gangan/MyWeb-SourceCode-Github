import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useUserStore } from '../store/useUserStore';
import { roleDisplayName, factionDisplayName } from '../utils/roles';
import type { GameHistory } from '../types';

export default function History() {
  const navigate = useNavigate();
  const user = useUserStore((s) => s.user);
  const [list, setList] = useState<GameHistory[]>([]);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!user) return;
    api
      .getHistory()
      .then((res) => {
        if (res.data.code === 0) {
          setList(res.data.data);
        }
      })
      .catch((err) => setError(err instanceof Error ? err.message : '获取历史失败'));
  }, [user]);

  return (
    <div className="flex min-h-screen flex-col items-center p-4">
      <div className="card-panel w-full max-w-2xl">
        <div className="mb-4 flex items-center justify-between">
          <h1 className="text-xl font-bold text-gold-400">对局历史</h1>
          <button className="btn-secondary" onClick={() => navigate('/lobby')}>
            返回大厅
          </button>
        </div>

        {error && <p className="mb-4 text-sm text-rose-600">{error}</p>}

        {list.length === 0 ? (
          <p className="py-8 text-center text-gray-400">暂无对局记录</p>
        ) : (
          <div className="flex flex-col gap-2">
            {list.map((h) => (
              <div
                key={h.id}
                className="flex items-center justify-between rounded-lg border border-night-600 bg-night-800 p-3"
              >
                <div>
                  <span className="font-semibold">{roleDisplayName(h.role)}</span>
                  <span className="ml-2 text-xs text-gray-400">
                    {factionDisplayName(h.faction)}
                  </span>
                </div>
                <div className="flex items-center gap-3 text-sm">
                  <span
                    className={h.result === 'win' ? 'text-emerald-600' : 'text-rose-600'}
                  >
                    {h.result === 'win' ? '胜利' : '失败'}
                  </span>
                  <span className="text-xs text-gray-500">
                    {new Date(h.createdAt).toLocaleString()}
                  </span>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
