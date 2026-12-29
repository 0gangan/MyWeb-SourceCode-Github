import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useUserStore } from '../store/useUserStore';
import { AmbientBackdrop, Icon, TopBar } from '../components/Ui';

const SEAT_OPTIONS = [5, 6, 7, 8, 9, 10];

export default function Lobby() {
  const navigate = useNavigate();
  const user = useUserStore((s) => s.user);
  const logout = useUserStore((s) => s.logout);
  const [roomCode, setRoomCode] = useState('');
  const [maxPlayers, setMaxPlayers] = useState(5);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState<'create' | 'join' | null>(null);

  const handleCreate = async () => {
    if (!user) return;
    setLoading('create');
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
      setLoading(null);
    }
  };

  const handleJoin = async () => {
    if (!user) return;
    const code = roomCode.trim();
    if (!code) {
      setError('请输入房间码');
      return;
    }
    setLoading('join');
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
      setLoading(null);
    }
  };

  return (
    <div className="av-page av-lobby-page">
      <AmbientBackdrop variant="lake" />
      <TopBar
        backHref="/games/"
        backLabel="游戏大厅"
        userName={user?.username}
        onHistory={() => navigate('/history')}
        onLogout={async () => {
          await logout();
          navigate('/login');
        }}
      />

      <main className="av-wrap av-lobby-shell">
        <section className="av-lobby-hero" aria-labelledby="av-lobby-title">
          <div className="av-eyebrow">
            <span className="av-eyebrow-line" />
            THE ONCE AND FUTURE KING
          </div>
          <h1 id="av-lobby-title" className="av-hero-title">
            谎言入席，
            <br />
            <span>忠诚加冕。</span>
          </h1>
          <p className="av-hero-lede">
            圆桌之上，没有人知道每一张面具背后的真正阵营。
            <br className="av-desktop-br" />
            星辰已落座，请用推理找出梅林，用信任守住最后一道光。
          </p>

          <div className="av-hero-art" aria-hidden="true">
            <div className="av-hero-halo" />
            <div className="av-hero-table-ring">
              <span className="av-hero-table-mark">
                <Icon name="sword" size={24} />
              </span>
            </div>
            <figure className="av-hero-card is-left">
              <img src="/roles/%E8%8E%AB%E7%94%98%E5%A8%9C.png" alt="" draggable={false} />
            </figure>
            <figure className="av-hero-card is-right">
              <img src="/roles/%E8%8E%AB%E5%BE%B7%E9%9B%B7%E5%BE%B7.png" alt="" draggable={false} />
            </figure>
            <figure className="av-hero-card is-center">
              <img src="/roles/%E6%A2%85%E6%9E%97.png" alt="" draggable={false} />
            </figure>
            <span className="av-hero-star is-one" />
            <span className="av-hero-star is-two" />
            <span className="av-hero-star is-three" />
          </div>

          <ul className="av-feature-row" aria-label="玩法特点">
            <li>
              <Icon name="users" size={17} />
              <span><b>5–10 人</b> 圆桌推理</span>
            </li>
            <li>
              <Icon name="volume" size={17} />
              <span><b>实时语音</b> 自由发言</span>
            </li>
            <li>
              <Icon name="eye" size={17} />
              <span><b>多角色</b> 阵营博弈</span>
            </li>
          </ul>
        </section>

        <section className="av-lobby-panel" aria-label="进入圆桌">
          <div className="av-panel-corner is-tl" aria-hidden="true" />
          <div className="av-panel-corner is-br" aria-hidden="true" />

          <header className="av-entry-head">
            <div>
              <span className="av-section-kicker">TAKE YOUR SEAT</span>
              <h2>入席圆桌</h2>
            </div>
            <span className="av-card-back-seal" aria-hidden="true">
              <Icon name="sparkle" size={24} />
            </span>
          </header>
          <p className="av-entry-desc">
            创建一间只属于你们的议事厅，或凭好友的房间码推门而入。
          </p>

          <div className="av-form-block">
            <div className="av-form-label-row">
              <span className="av-form-step">01</span>
              <div>
                <label className="av-form-label">创建房间</label>
                <p className="av-form-hint">选择圆桌可容纳的骑士人数</p>
              </div>
            </div>
            <div className="av-seat-picker" role="radiogroup" aria-label="选择房间人数上限">
              {SEAT_OPTIONS.map((n) => {
                const active = maxPlayers === n;
                return (
                  <button
                    key={n}
                    type="button"
                    role="radio"
                    aria-checked={active}
                    className={`av-seat-option${active ? ' is-active' : ''}`}
                    onClick={() => {
                      setMaxPlayers(n);
                      if (error) setError('');
                    }}
                    disabled={loading !== null}
                  >
                    <span className="av-seat-option-num">{n}</span>
                    <span className="av-seat-option-label">席</span>
                  </button>
                );
              })}
            </div>
            <button
              type="button"
              className="av-btn av-btn-primary av-btn-wide"
              onClick={() => void handleCreate()}
              disabled={loading !== null}
            >
              {loading === 'create' ? (
                <span className="av-button-loading">正在点亮烛火…</span>
              ) : (
                <>
                  <Icon name="sword" size={18} />
                  <span>创建圆桌</span>
                  <span className="av-btn-meta">{maxPlayers} 人</span>
                  <Icon name="arrow-right" size={17} className="av-btn-arrow" />
                </>
              )}
            </button>
          </div>

          <div className="av-or-divider">
            <span>或，凭邀请函入席</span>
          </div>

          <form
            className="av-form-block"
            onSubmit={(e) => {
              e.preventDefault();
              void handleJoin();
            }}
          >
            <div className="av-form-label-row">
              <span className="av-form-step">02</span>
              <div>
                <label className="av-form-label" htmlFor="av-room-code">加入房间</label>
                <p className="av-form-hint">请输入好友分享给你的房间码</p>
              </div>
            </div>
            <div className="av-join-row">
              <div className="av-input-shell">
                <Icon name="key" size={17} />
                <input
                  id="av-room-code"
                  className="av-input av-code-input"
                  value={roomCode}
                  onChange={(e) => {
                    setRoomCode(e.target.value);
                    if (error) setError('');
                  }}
                  placeholder="房 间 码"
                  maxLength={8}
                  autoComplete="off"
                  autoCapitalize="characters"
                  spellCheck={false}
                  aria-label="房间码"
                />
              </div>
              <button
                type="submit"
                className="av-btn av-btn-ghost"
                disabled={loading !== null}
              >
                {loading === 'join' ? '正在叩门…' : '加入'}
                {loading !== 'join' && <Icon name="arrow-right" size={16} />}
              </button>
            </div>
          </form>

          {error && (
            <p className="av-alert" role="alert">
              <Icon name="shield" size={16} />
              <span>{error}</span>
            </p>
          )}

          <footer className="av-entry-foot">
            <Icon name="shield" size={15} />
            <span>身份仅自己可见 · 房间内实时语音 · 无需下载</span>
          </footer>
        </section>
      </main>

      <footer className="av-wrap av-page-foot">
        <span>AVALON</span>
        <span>以信任为剑，以谎言为盾</span>
        <span>0GANGAN.CN</span>
      </footer>
    </div>
  );
}
