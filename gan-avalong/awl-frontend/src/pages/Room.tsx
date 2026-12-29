import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { connectWs, subscribeDestination, onMessage, disconnectWs } from '../ws/client';
import { useUserStore } from '../store/useUserStore';
import { useGameStore } from '../store/useGameStore';
import PlayerSeat from '../components/PlayerSeat';
import { AmbientBackdrop, Brand, Icon } from '../components/Ui';
import type { RoomVO } from '../types';

export default function Room() {
  const { roomCode } = useParams<{ roomCode: string }>();
  const navigate = useNavigate();
  const user = useUserStore((s) => s.user);
  const setGame = useGameStore((s) => s.setGame);
  const [room, setRoom] = useState<RoomVO | null>(null);
  const [error, setError] = useState('');
  const [starting, setStarting] = useState(false);
  const [copied, setCopied] = useState(false);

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

  const handleCopy = async () => {
    if (!room) return;
    try {
      await navigator.clipboard.writeText(room.roomCode);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      setError('复制失败，请手动选择房间码');
    }
  };

  const isHost = room && user ? room.hostId === user.id : false;
  const canStart = Boolean(isHost && room && room.playerCount >= 5);
  const playerCount = room?.playerCount ?? 0;
  const maxPlayers = room?.maxPlayers ?? 5;
  const progress = Math.min(100, Math.round((playerCount / Math.max(1, maxPlayers)) * 100));
  const missing = Math.max(0, 5 - playerCount);
  const sortedPlayers = room?.players
    ? [...room.players].sort((a, b) => a.seat - b.seat)
    : [];
  const slots = Array.from({ length: room?.maxPlayers ?? 0 }, (_, i) => sortedPlayers[i] ?? null);

  return (
    <div className="av-page av-room-page">
      <AmbientBackdrop variant="hall" />

      <header className="av-topbar av-wrap">
        <Brand />
        <div className="av-topbar-actions">
          <span className="av-live-pill">
            <i aria-hidden="true" />
            候场中
          </span>
          {user?.username && (
            <div className="av-user" title={`已登录：${user.username}`}>
              <span className="av-user-avatar">{Array.from(user.username)[0]?.toUpperCase()}</span>
              <span className="av-user-name">{user.username}</span>
            </div>
          )}
        </div>
      </header>

      <main className="av-wrap av-room-shell">
        <header className="av-room-head">
          <div>
            <div className="av-eyebrow">
              <span className="av-eyebrow-line" />
              THE ROUND TABLE AWAITS
            </div>
            <h1 className="av-page-title">
              圆桌虚位以待<span>。</span>
            </h1>
          </div>
          <p className="av-room-head-note">
            把邀请函交给值得信任的骑士。
            <br className="av-desktop-br" />
            当烛火聚齐，真相与谎言才会同时落座。
          </p>
        </header>

        <section className="av-invite-card" aria-label="房间邀请函">
          <div className="av-invite-seal" aria-hidden="true">
            <Icon name="crown" size={26} />
          </div>
          <div className="av-invite-main">
            <span className="av-section-kicker">ROOM CODE · 房间邀请函</span>
            <div className="av-room-code-line">
              <span className="av-room-code">{room?.roomCode ?? '······'}</span>
              <span className="av-invite-room-meta">
                {playerCount} / {maxPlayers} 位骑士已入席
              </span>
            </div>
          </div>
          <div className="av-invite-actions">
            <button
              type="button"
              className="av-btn av-btn-soft"
              onClick={() => void handleCopy()}
              disabled={!room}
            >
              <Icon name={copied ? 'check' : 'copy'} size={16} />
              {copied ? '已复制' : '复制房间码'}
            </button>
            <span className="av-invite-hint">好友在大厅输入此码即可加入</span>
          </div>
        </section>

        <div className="av-room-grid">
          <section className="av-panel av-seats-panel" aria-labelledby="av-seats-title">
            <header className="av-panel-head">
              <div>
                <span className="av-section-kicker">THE GUESTS</span>
                <h2 id="av-seats-title">圆桌席位</h2>
              </div>
              <span className="av-count-badge">
                <Icon name="users" size={14} />
                {playerCount} / {maxPlayers}
              </span>
            </header>

            {room ? (
              slots.length > 0 ? (
                <div className="av-seat-grid">
                  {slots.map((p, index) =>
                    p ? (
                      <PlayerSeat
                        key={p.seat}
                        player={p}
                        isSelf={user?.id === p.userId}
                        isLeader={room.hostId === p.userId}
                      />
                    ) : (
                      <div className="av-seat-empty" key={`empty-${index}`}>
                        <span className="av-empty-sigil" aria-hidden="true">
                          <Icon name="users" size={19} />
                        </span>
                        <div className="av-empty-copy">
                          <strong>席位 {index + 1}</strong>
                          <span>虚位以待</span>
                        </div>
                      </div>
                    ),
                  )}
                </div>
              ) : (
                <div className="av-room-empty">
                  <span className="av-spinner" aria-hidden="true" />
                  <p>正在布置席位…</p>
                </div>
              )
            ) : (
              <div className="av-room-empty">
                <span className="av-spinner" aria-hidden="true" />
                <p>{error || '正在获取房间信息…'}</p>
              </div>
            )}
          </section>

          <aside className="av-room-aside">
            <section className="av-panel av-ready-panel" aria-labelledby="av-ready-title">
              <span className="av-section-kicker">GATHER THE KNIGHTS</span>
              <h2 id="av-ready-title">
                {canStart ? '圆桌已就绪，可以开场' : isHost ? '等待骑士入席' : '静候房主开场'}
              </h2>

              <div className="av-ready-meter">
                <div className="av-progress-ring" style={{ background: `conic-gradient(#e5c17b ${progress * 3.6}deg, rgba(229, 193, 123, 0.13) 0deg)` }}>
                  <div className="av-progress-inner">
                    <strong>{playerCount}</strong>
                    <span>/ {maxPlayers}</span>
                  </div>
                </div>
                <div className="av-ready-meter-copy">
                  <p>
                    {missing > 0
                      ? `至少还需 ${missing} 位骑士，方可开启圆桌。`
                      : playerCount < maxPlayers
                        ? `已可开始，仍可等待 ${maxPlayers - playerCount} 位好友入席。`
                        : '所有席位已满，可以开启对局。'}
                  </p>
                  <div className="av-progress-line">
                    <span style={{ width: `${progress}%` }} />
                  </div>
                </div>
              </div>

              <ol className="av-ready-steps">
                <li>
                  <span className="av-step-num">01</span>
                  <div>
                    <strong>递出邀请函</strong>
                    <p>复制房间码，交给好友在大厅加入。</p>
                  </div>
                </li>
                <li>
                  <span className="av-step-num">02</span>
                  <div>
                    <strong>至少五位入席</strong>
                    <p>满 5 人后，房主即可开启圆桌。</p>
                  </div>
                </li>
                <li>
                  <span className="av-step-num">03</span>
                  <div>
                    <strong>星辉揭示身份</strong>
                    <p>入局后身份仅自己可见，请守住你的秘密。</p>
                  </div>
                </li>
              </ol>

              {error && (
                <p className="av-alert" role="alert">
                  <Icon name="shield" size={16} />
                  <span>{error}</span>
                </p>
              )}

              <div className="av-ready-actions">
                {isHost ? (
                  <button
                    type="button"
                    className="av-btn av-btn-primary av-btn-wide"
                    onClick={() => void handleStart()}
                    disabled={!canStart || starting}
                  >
                    <Icon name="sword" size={18} />
                    {starting
                      ? '正在开启圆桌…'
                      : canStart
                        ? '开始对局'
                        : missing > 0
                          ? `还差 ${missing} 位骑士`
                          : '等待更多骑士'}
                    {!starting && canStart && (
                      <Icon name="arrow-right" size={17} className="av-btn-arrow" />
                    )}
                  </button>
                ) : (
                  <div className="av-waiting-box" role="status">
                    <span className="av-pulse-dot" aria-hidden="true" />
                    <span>等待房主开始对局…</span>
                  </div>
                )}

                <button
                  type="button"
                  className="av-btn av-btn-ghost av-btn-wide"
                  onClick={() => void handleLeave()}
                  disabled={!room}
                >
                  <Icon name="logout" size={16} />
                  离开房间
                </button>
              </div>
            </section>
          </aside>
        </div>
      </main>

      <footer className="av-wrap av-page-foot">
        <span>AVALON</span>
        <span>以信任为剑，以谎言为盾</span>
        <span>0GANGAN.CN</span>
      </footer>
    </div>
  );
}
