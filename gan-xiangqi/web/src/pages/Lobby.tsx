import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, errorMessage } from '../api';
import XiangqiTopbar from '../components/XiangqiTopbar';
import type { XiangqiAiLevel, XiangqiAiInfo } from '../types';

const FALLBACK_AI_LEVELS: XiangqiAiLevel[] = [
  { code: 'BEGINNER', label: '入门', nickname: 'AI小淦 · 入门', userId: -101, description: '熟悉规则，轻松对弈' },
  { code: 'INTERMEDIATE', label: '进阶', nickname: 'AI小淦 · 进阶', userId: -102, description: '攻守均衡，认真拆招' },
  { code: 'MASTER', label: '高手', nickname: 'AI小淦 · 高手', userId: -103, description: '多步推演，棋力较量' },
];

const AI_SEALS: Record<string, string> = { BEGINNER: '入', INTERMEDIATE: '进', MASTER: '高' };

export default function Lobby() {
  const navigate = useNavigate();
  const [roomCode, setRoomCode] = useState('');
  const [error, setError] = useState('');
  const [joinError, setJoinError] = useState('');
  const [loading, setLoading] = useState<'create' | 'join' | 'ai' | null>(null);
  const [aiInfo, setAiInfo] = useState<XiangqiAiInfo | null>(null);
  const [aiLevel, setAiLevel] = useState('INTERMEDIATE');

  useEffect(() => {
    let alive = true;
    api.getAiInfo()
      .then((res) => {
        if (!alive || res.code !== 0) return;
        setAiInfo(res.data);
        if (res.data.levels?.length && !res.data.levels.some((item) => item.code === aiLevel)) {
          setAiLevel(String(res.data.levels[0].code));
        }
      })
      .catch(() => {
        // AI 能力展示失败不影响真人房；开局失败时后端会给出明确错误。
      });
    return () => {
      alive = false;
    };
    // 仅在进入大厅时获取一次 AI 能力
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const aiLevels: XiangqiAiLevel[] = aiInfo?.levels?.length ? aiInfo.levels : FALLBACK_AI_LEVELS;
  const selectedAi = aiLevels.find((item) => item.code === aiLevel) ?? aiLevels[0];

  const handleCreate = async () => {
    if (loading) return;
    setLoading('create');
    setError('');
    setJoinError('');
    try {
      const res = await api.createRoom();
      if (res.code !== 0) {
        setError(res.message || '创建房间失败');
        return;
      }
      navigate(`/room/${res.data.roomCode}`);
    } catch (err) {
      setError(errorMessage(err, '创建房间失败，请稍后再试'));
    } finally {
      setLoading(null);
    }
  };

  const handleJoin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (loading) return;
    const code = roomCode.trim();
    if (!/^\d{6}$/.test(code)) {
      setError('');
      setJoinError('请输入 6 位数字房间码');
      return;
    }
    setLoading('join');
    setError('');
    setJoinError('');
    try {
      const res = await api.joinRoom(code);
      if (res.code !== 0) {
        setJoinError(res.message || '加入房间失败');
        return;
      }
      navigate(`/room/${res.data.roomCode}`);
    } catch (err) {
      setJoinError(errorMessage(err, '加入房间失败，请检查房间码后重试'));
    } finally {
      setLoading(null);
    }
  };

  const handleAiGame = async () => {
    if (loading) return;
    setLoading('ai');
    setError('');
    setJoinError('');
    try {
      const res = await api.createAiGame(aiLevel);
      if (res.code !== 0) {
        setError(res.message || '开局失败');
        return;
      }
      navigate(`/game/${res.data.gameId}`);
    } catch (err) {
      setError(errorMessage(err, 'AI 棋手暂时无法应战，请稍后再试'));
    } finally {
      setLoading(null);
    }
  };

  return (
    <div className="xq-shell">
      <div className="mx-auto w-full max-w-5xl px-4 py-5 sm:px-6 sm:py-7">
        <XiangqiTopbar backLabel="返回游戏大厅" backTo="/games/" externalBack />

        <main className="xq-lobby-grid">
          <section className="xq-lobby-hero">
            <div className="xq-eyebrow">
              <span className="xq-eyebrow-line" />
              CHINESE CHESS
            </div>
            <h1 className="xq-title">中国象棋</h1>
            <p className="xq-subtitle">
              楚河汉界，方寸之间。
              <br />
              创建一间房，邀好友手谈；或与 AI小淦拆招。
            </p>

            <div className="xq-hero-pieces" aria-hidden="true">
              <span className="xq-show-piece xq-show-red">帥</span>
              <span className="xq-show-piece xq-show-black">車</span>
              <span className="xq-show-piece xq-show-black">馬</span>
              <span className="xq-show-piece xq-show-red">炮</span>
              <span className="xq-show-piece xq-show-red">兵</span>
            </div>

            <ul className="xq-feature-list">
              <li><span className="xq-feature-dot" />标准象棋规则，红方先行</li>
              <li><span className="xq-feature-dot" />6 位房间码，发给好友即可加入</li>
              <li><span className="xq-feature-dot" />AI小淦棋手，三档棋力即开即战</li>
            </ul>
          </section>

          <section className="xq-lobby-actions">
            <div>
              <div className="xq-section-kicker">创建对局</div>
              <h2 className="xq-section-title">开一间房，执红先行</h2>
              <p className="xq-section-desc">
                创建后会生成一个 6 位房间码，把房间码发给好友，对方加入后由你开始对局。
              </p>
              <button
                type="button"
                className="xq-btn xq-btn-primary xq-btn-wide"
                onClick={handleCreate}
                disabled={loading !== null}
              >
                {loading === 'create' ? '正在创建房间…' : '创建房间'}
              </button>
            </div>

            <div className="xq-divider">
              <span>或加入好友的房间</span>
            </div>

            <form onSubmit={handleJoin} className="xq-join-form">
              <label htmlFor="xq-room-code" className="xq-field-label">房间码</label>
              <div className="xq-join-row">
                <div className="xq-join-field">
                  <input
                    id="xq-room-code"
                    className="xq-input xq-code-input"
                    value={roomCode}
                    onChange={(e) => {
                      setRoomCode(e.target.value.replace(/\D/g, '').slice(0, 6));
                      if (joinError) setJoinError('');
                    }}
                    placeholder="6 位房间码"
                    inputMode="numeric"
                    autoComplete="off"
                    maxLength={6}
                    aria-label="6 位房间码"
                    aria-invalid={joinError ? true : undefined}
                    aria-describedby={joinError ? 'xq-join-error' : undefined}
                  />
                  {joinError && (
                    <p id="xq-join-error" className="xq-error xq-join-error" role="alert">
                      {joinError}
                    </p>
                  )}
                </div>
                <button type="submit" className="xq-btn xq-btn-ghost" disabled={loading !== null}>
                  {loading === 'join' ? '加入中…' : '加入房间'}
                </button>
              </div>
            </form>

            <section className="xq-ai-panel" aria-labelledby="xq-ai-title">
              <div className="xq-ai-head">
                <div>
                  <div className="xq-section-kicker">人机对弈</div>
                  <h3 id="xq-ai-title" className="xq-ai-title">约战 AI小淦</h3>
                </div>
              </div>
              <p className="xq-ai-sub">你执红先行，AI小淦执黑。选一档棋力，即刻落座。</p>
              <div className="xq-ai-levels" role="radiogroup" aria-label="选择 AI 棋力">
                {aiLevels.map((item) => {
                  const active = item.code === aiLevel;
                  return (
                    <button
                      key={item.code}
                      type="button"
                      role="radio"
                      aria-checked={active}
                      className={`xq-ai-level${active ? ' xq-ai-level-active' : ''}`}
                      onClick={() => {
                        setAiLevel(String(item.code));
                        setError('');
                        setJoinError('');
                      }}
                      disabled={loading !== null}
                    >
                      <span className="xq-ai-level-seal" aria-hidden="true">{AI_SEALS[item.code] ?? '淦'}</span>
                      <span>{item.label}</span>
                    </button>
                  );
                })}
              </div>
              <p className="xq-ai-desc">{selectedAi.description}</p>
              <button
                type="button"
                className="xq-btn xq-btn-primary xq-btn-wide xq-ai-start"
                onClick={() => void handleAiGame()}
                disabled={loading !== null}
              >
                {loading === 'ai' ? '正在摆好棋盘…' : `开始对弈 · ${selectedAi.label}`}
              </button>
            </section>

            {error && <p className="xq-error" role="alert">{error}</p>}
          </section>
        </main>
      </div>
    </div>
  );
}
