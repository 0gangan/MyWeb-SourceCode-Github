import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { connectWs, subscribeDestination, onMessage, disconnectWs } from '../ws/client';
import { useUserStore } from '../store/useUserStore';
import { useGameStore } from '../store/useGameStore';
import PlayerSeat from '../components/PlayerSeat';
import type { RoomVO } from '../types';

export default function Room() {
  const { roomCode } = useParams<{ roomCode: string }>();
  const navigate = useNavigate();
  const user = useUserStore((s) => s.user);
  const setGame = useGameStore((s) => s.setGame);
  const [room, setRoom] = useState<RoomVO | null>(null);
  const [error, setError] = useState('');
  const [starting, setStarting] = useState(false);

  const refreshRoom = async () => {
    if (!roomCode) return;
    try {
      const res = await api.getRoom(roomCode);
      if (res.data.code === 0) {
        setRoom(res.data.data);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : '获取房间失败');
    }
  };

  useEffect(() => {
    refreshRoom();
  }, [roomCode]);

  useEffect(() => {
    if (!user) return;
    connectWs();
    subscribeDestination(`/topic/room/${roomCode}`);
    const off = onMessage((msg) => {
      if (msg.type !== 'ROOM_UPDATE') return;
      // 开局广播带 gameId，跳转到对局页
      if (msg.gameId != null) {
        navigate(`/game/${msg.gameId}`);
        return;
      }
      // 普通房间广播：仅当 data 含完整玩家列表时才更新
      const data = msg.data as RoomVO | null;
      if (data && Array.isArray(data.players)) {
        setRoom(data);
      }
    });
    return () => {
      off();
      disconnectWs();
    };
  }, [user, roomCode]);

  const handleStart = async () => {
    if (!user || !room) return;
    setStarting(true);
    setError('');
    try {
      const res = await api.startGame(room.roomId);
      if (res.data.code !== 0) {
        setError(res.data.message);
        return;
      }
      setGame(res.data.data);
      navigate(`/game/${res.data.data.gameId}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : '开始对局失败');
    } finally {
      setStarting(false);
    }
  };

  const handleLeave = async () => {
    if (!user || !room) return;
    try {
      await api.leaveRoom(room.roomCode);
    } finally {
      disconnectWs();
      navigate('/lobby');
    }
  };

  const isHost = room && user ? room.hostId === user.id : false;
  const canStart = isHost && room && room.playerCount >= 5;

  return (
    <div className="flex min-h-screen flex-col items-center justify-center p-4">
      <div className="card-panel w-full max-w-2xl">
        <div className="mb-4 flex items-center justify-between">
          <div>
            <h1 className="text-xl font-bold text-gold-400">房间 {room?.roomCode}</h1>
            <p className="text-sm text-gray-400">
              人数 {room?.playerCount}/{room?.maxPlayers} · 满 5 人即可开始
            </p>
          </div>
          <button className="btn-secondary" onClick={handleLeave}>
            离开房间
          </button>
        </div>

        {room && Array.isArray(room.players) && room.players.length > 0 ? (
          <div className="flex flex-wrap justify-center gap-3">
            {room.players.map((p) => (
              <PlayerSeat
                key={p.seat}
                player={p}
                isSelf={user?.id === p.userId}
                isLeader={room.hostId === p.userId}
              />
            ))}
          </div>
        ) : (
          <p className="py-8 text-center text-gray-400">等待玩家加入…</p>
        )}

        {error && <p className="mt-4 text-sm text-rose-600">{error}</p>}

        {isHost && (
          <div className="mt-6 flex justify-center">
            <button
              className="btn-primary"
              onClick={handleStart}
              disabled={!canStart || starting}
            >
              {starting ? '开始中…' : '开始对局'}
            </button>
          </div>
        )}
        {!isHost && (
          <p className="mt-6 text-center text-sm text-gray-500">
            等待房主开始对局…
          </p>
        )}
      </div>
    </div>
  );
}
