import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api, errorMessage } from '../api';
import { useAuth } from '../auth';
import XiangqiTopbar from '../components/XiangqiTopbar';
import type { XiangqiRoomVO } from '../types';
import {
  asRoomVO,
  connectWs,
  disconnectWs,
  onMessage,
  roomTopic,
  subscribeDestination,
} from '../ws/client';

type BusyAction = 'start' | 'leave' | 'join' | null;

export default function Room() {
  const { roomCode: roomCodeParam } = useParams<{ roomCode: string }>();
  const roomCode = (roomCodeParam ?? '').trim().toUpperCase();
  const navigate = useNavigate();
  const { user } = useAuth();
  const [room, setRoom] = useState<XiangqiRoomVO | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState<BusyAction>(null);
  const [copied, setCopied] = useState(false);
  const navigatingRef = useRef(false);

  const applyRoom = useCallback(
    (data: XiangqiRoomVO) => {
      setRoom(data);
      if (data.status === 1 && data.gameId && !navigatingRef.current) {
        navigatingRef.current = true;
        navigate(`/game/${data.gameId}`);
      }
    },
    [navigate],
  );

  useEffect(() => {
    if (!roomCode) {
      setLoading(false);
      setError('房间码不能为空');
      return;
    }
    let cancelled = false;
    navigatingRef.current = false;
    const load = async (initial: boolean) => {
      try {
        const res = await api.getRoom(roomCode);
        if (cancelled) return;
        if (res.code !== 0) {
          if (initial) setError(res.message || '房间不存在');
          return;
        }
        applyRoom(res.data);
        if (initial) setError('');
      } catch (err) {
        if (!cancelled && initial) {
          setError(errorMessage(err, '获取房间失败，请检查网络'));
        }
      } finally {
        if (!cancelled && initial) setLoading(false);
      }
    };
    void load(true);
    const timer = window.setInterval(() => {
      void load(false);
    }, 2500);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, [roomCode, applyRoom]);

  useEffect(() => {
    if (!roomCode) return;
    connectWs();
    subscribeDestination(roomTopic(roomCode));
    const off = onMessage((msg) => {
      if (msg.type !== 'ROOM_UPDATE' || msg.roomCode !== roomCode) return;
      const data = asRoomVO(msg.data);
      if (data) applyRoom(data);
    });
    return () => {
      off();
      disconnectWs();
    };
  }, [roomCode, applyRoom]);

  const handleCopy = async () => {
    if (!room) return;
    try {
      await navigator.clipboard.writeText(room.roomCode);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      setError('复制失败，请长按或手动选择房间码');
    }
  };

  const handleStart = async () => {
    if (!room || !user || busy) return;
    setBusy('start');
    setError('');
    try {
      const res = await api.startGame(room.roomId);
      if (res.code !== 0) {
        setError(res.message || '开始对局失败');
        return;
      }
      if (!navigatingRef.current) {
        navigatingRef.current = true;
        navigate(`/game/${res.data.gameId}`);
      }
    } catch (err) {
      setError(errorMessage(err, '开始对局失败，请稍后再试'));
    } finally {
      setBusy(null);
    }
  };

  const handleJoinSelf = async () => {
    if (!room || busy) return;
    setBusy('join');
    setError('');
    try {
      const res = await api.joinRoom(room.roomCode);
      if (res.code !== 0) {
        setError(res.message || '加入房间失败');
        return;
      }
      applyRoom(res.data);
    } catch (err) {
      setError(errorMessage(err, '加入房间失败，请稍后再试'));
    } finally {
      setBusy(null);
    }
  };

  const handleLeave = async () => {
    if (busy === 'leave') return;
    if (!room || room.status !== 0) {
      navigate('/lobby');
      return;
    }
    setBusy('leave');
    setError('');
    try {
      const res = await api.leaveRoom(room.roomCode);
      if (res.code !== 0) {
        setError(res.message || '离开房间失败');
        return;
      }
      navigate('/lobby');
    } catch (err) {
      setError(errorMessage(err, '离开房间失败，请稍后再试'));
    } finally {
      setBusy(null);
    }
  };

  if (loading && !room) {
    return (
      <div className="xq-shell">
        <div className="mx-auto w-full max-w-5xl px-4 py-5 sm:px-6 sm:py-7">
          <XiangqiTopbar backLabel="返回大厅" onBack={() => navigate('/lobby')} />
          <div className="xq-state-card">
            <span className="xq-loader" aria-hidden="true" />
            <p>正在进入房间…</p>
          </div>
        </div>
      </div>
    );
  }

  if (!room) {
    return (
      <div className="xq-shell">
        <div className="mx-auto w-full max-w-5xl px-4 py-5 sm:px-6 sm:py-7">
          <XiangqiTopbar backLabel="返回大厅" onBack={() => navigate('/lobby')} />
          <div className="xq-state-card">
            <div className="xq-state-glyph" aria-hidden="true">棋</div>
            <h1>没有找到这个房间</h1>
            <p>{error || '房间可能已被解散，或房间码有误。'}</p>
            <button
              type="button"
              className="xq-btn xq-btn-primary"
              onClick={() => navigate('/lobby')}
            >
              返回象棋大厅
            </button>
          </div>
        </div>
      </div>
    );
  }

  const red = room.players.find((p) => p.seat === 0) ?? null;
  const black = room.players.find((p) => p.seat === 1) ?? null;
  const isRed = !!user && red?.userId === user.id;
  const isBlack = !!user && black?.userId === user.id;
  const isPlayer = isRed || isBlack;
  const isHost = !!user && room.hostId === user.id;
  const isFull = room.playerCount >= 2;
  const canStart = isHost && isFull && room.status === 0;

  return (
    <div className="xq-shell">
      <div className="mx-auto w-full max-w-5xl px-4 py-5 sm:px-6 sm:py-7">
        <XiangqiTopbar backLabel="离开房间" onBack={handleLeave} />

        <main className="xq-room-layout">
          <section className="xq-room-main">
            <div className="xq-eyebrow">
              <span className="xq-eyebrow-line" />
              XIANGQI ROOM
            </div>
            <h1 className="xq-room-title">
              对局房间
              <span className="xq-room-code">{room.roomCode}</span>
            </h1>
            <p className="xq-room-lede">
              把房间码发给好友，对方在象棋大厅输入房间码即可入座。两人到齐后由房主开始对局。
            </p>

            <div className="xq-seats">
              <div className={`xq-seat-card ${isRed ? 'xq-seat-me' : ''}`}>
                <div className="xq-seat-side">
                  <span className="xq-seat-disc xq-disc-red" aria-hidden="true">帅</span>
                  <div>
                    <div className="xq-seat-role">红方 · 先手</div>
                    <div className="xq-seat-name">{red?.nickname ?? '等待入座'}</div>
                  </div>
                </div>
                <div className="xq-seat-badges">
                  {isHost && <span className="xq-tag xq-tag-gold">房主</span>}
                  {isRed && <span className="xq-tag xq-tag-blue">你</span>}
                </div>
              </div>

              <div className="xq-seat-vs" aria-hidden="true">对弈</div>

              <div className={`xq-seat-card ${isBlack ? 'xq-seat-me' : ''} ${black ? '' : 'xq-seat-empty'}`}>
                <div className="xq-seat-side">
                  <span className="xq-seat-disc xq-disc-black" aria-hidden="true">将</span>
                  <div>
                    <div className="xq-seat-role">黑方 · 后手</div>
                    <div className={`xq-seat-name ${black ? '' : 'xq-seat-waiting'}`}>
                      {black?.nickname ?? '等待对手加入…'}
                    </div>
                  </div>
                </div>
                <div className="xq-seat-badges">
                  {isBlack && <span className="xq-tag xq-tag-blue">你</span>}
                </div>
              </div>
            </div>

            <div className="xq-code-strip">
              <div>
                <span className="xq-code-strip-label">房间码</span>
                <strong className="xq-code-big">{room.roomCode}</strong>
              </div>
              <button type="button" className="xq-btn xq-btn-ghost xq-btn-sm" onClick={handleCopy}>
                {copied ? '已复制' : '复制房间码'}
              </button>
            </div>

            {error && <p className="xq-error" role="alert">{error}</p>}
          </section>

          <aside className="xq-room-aside">
            <div className="xq-side-card xq-room-status-card">
              <div className="xq-section-kicker">房间状态</div>
              {room.status === 0 && (
                <>
                  <h2 className="xq-side-title">
                    {isFull ? '两位棋手已就位' : '等待另一位棋手'}
                  </h2>
                  <div className="xq-player-progress" aria-hidden="true">
                    <span className={red ? 'is-filled xq-progress-red' : ''} />
                    <span className={black ? 'is-filled xq-progress-black' : ''} />
                  </div>
                  <p className="xq-side-desc">
                    {isFull
                      ? (isHost ? '可以开始对局了，红方先行。' : '等待房主开始对局…')
                      : (isPlayer ? '把房间码分享给好友，等对方入座。' : '房间还有一个空位，可以直接加入。')}
                  </p>

                  {isHost && (
                    <button
                      type="button"
                      className="xq-btn xq-btn-primary xq-btn-wide"
                      onClick={handleStart}
                      disabled={!canStart || busy !== null}
                    >
                      {busy === 'start' ? '正在开局…' : '开始对局'}
                    </button>
                  )}

                  {!isPlayer && !isFull && (
                    <button
                      type="button"
                      className="xq-btn xq-btn-primary xq-btn-wide"
                      onClick={handleJoinSelf}
                      disabled={busy !== null}
                    >
                      {busy === 'join' ? '正在入座…' : '加入房间 · 执黑'}
                    </button>
                  )}

                  {!isHost && isPlayer && (
                    <div className="xq-wait-line">
                      <span className="xq-pulse-dot" aria-hidden="true" />
                      等待房主开始对局
                    </div>
                  )}

                  {!isPlayer && isFull && (
                    <div className="xq-wait-line">
                      <span className="xq-pulse-dot" aria-hidden="true" />
                      房间已坐满，等待房主开始
                    </div>
                  )}
                </>
              )}

              {room.status === 2 && (
                <>
                  <h2 className="xq-side-title">本局已结束</h2>
                  <p className="xq-side-desc">这间房的棋局已经结束，可以回大厅开一间新房。</p>
                  {room.gameId && (
                    <button
                      type="button"
                      className="xq-btn xq-btn-primary xq-btn-wide"
                      onClick={() => navigate(`/game/${room.gameId}`)}
                    >
                      查看棋局
                    </button>
                  )}
                </>
              )}

              <div className="xq-aside-divider" />
              <button
                type="button"
                className="xq-text-btn"
                onClick={handleLeave}
                disabled={busy !== null}
              >
                {busy === 'leave' ? '正在离开…' : '离开房间'}
              </button>
            </div>

            <div className="xq-side-card xq-rule-card">
              <div className="xq-section-kicker">对局说明</div>
              <ul className="xq-rule-list">
                <li><span>先手</span>红方先行，双方轮流走一步</li>
                <li><span>胜负</span>将死对方或将帅困毙即获胜</li>
                <li><span>和棋</span>连续六十回合无吃子自动判和</li>
                <li><span>认输</span>对局中可认输，对方直接获胜</li>
              </ul>
            </div>
          </aside>
        </main>
      </div>
    </div>
  );
}
