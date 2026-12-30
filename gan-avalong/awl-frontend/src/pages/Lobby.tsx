import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useUserStore } from '../store/useUserStore';

export default function Lobby() {
  const navigate = useNavigate();
  const user = useUserStore((s) => s.user);
  const logout = useUserStore((s) => s.logout);
  const [roomCode, setRoomCode] = useState('');
  const [maxPlayers, setMaxPlayers] = useState(5);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleCreate = async () => {
    if (!user) return;
    setLoading(true);
    setError('');
    try {
      const res = await api.createRoom(maxPlayers);
      if (res.data.code !== 0) {
        setError(res.data.message);
        return;
      }
      navigate(`/room/${res.data.data.roomCode}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : '创建房间失败');
    } finally {
      setLoading(false);
    }
  };

  const handleJoin = async () => {
    if (!user) return;
    const code = roomCode.trim();
    if (!code) {
      setError('请输入房间码');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const res = await api.joinRoom(code);
      if (res.data.code !== 0) {
        setError(res.data.message);
        return;
      }
      navigate(`/room/${res.data.data.roomCode}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : '加入房间失败');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="relative flex min-h-screen flex-col items-center justify-center p-4">
      <a
        href="/games/"
        className="absolute left-4 top-4 z-10 inline-flex items-center gap-1.5 rounded-xl border border-black/10 bg-white/55 px-3 py-2 text-sm text-zinc-600 backdrop-blur transition hover:border-blue-500/30 hover:text-blue-600 sm:left-5 sm:top-5"
      >
        <span aria-hidden="true">←</span> 返回游戏大厅
      </a>
      <div className="card-panel w-full max-w-md">
        <div className="mb-6 flex items-center justify-between">
          <h1 className="text-xl font-bold text-gold-400">阿瓦隆大厅</h1>
          <div className="flex items-center gap-3">
            <button
              className="btn-secondary text-sm"
              onClick={() => navigate('/history')}
            >
              对局历史
            </button>
            <span className="text-sm text-gray-300">{user?.username}</span>
            <button
              className="text-sm text-gray-400 hover:text-gray-200"
              onClick={async () => {
                await logout();
                navigate('/login');
              }}
            >
              退出
            </button>
          </div>
        </div>

        <div className="mb-6 flex flex-col gap-4">
          <div>
            <label className="mb-1 block text-sm text-gray-300">创建房间 · 人数上限（5~10）</label>
            <div className="flex gap-2">
              <select
                className="input flex-1"
                value={maxPlayers}
                onChange={(e) => setMaxPlayers(Number(e.target.value))}
              >
                {[5, 6, 7, 8, 9, 10].map((n) => (
                  <option key={n} value={n}>
                    {n} 人
                  </option>
                ))}
              </select>
              <button className="btn-primary flex-1" onClick={handleCreate} disabled={loading}>
                创建房间
              </button>
            </div>
          </div>

          <div>
            <label className="mb-1 block text-sm text-gray-300">加入房间 · 输入房间码</label>
            <div className="flex gap-2">
              <input
                className="input flex-1 uppercase"
                value={roomCode}
                onChange={(e) => setRoomCode(e.target.value)}
                placeholder="6 位房间码"
                maxLength={8}
              />
              <button className="btn-primary flex-1" onClick={handleJoin} disabled={loading}>
                加入房间
              </button>
            </div>
          </div>
        </div>

        {error && <p className="text-sm text-rose-600">{error}</p>}
      </div>
    </div>
  );
}
