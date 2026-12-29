import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useUserStore } from '../store/useUserStore';
import { roleDisplayName, factionDisplayName, getRoleImage, ROLE_NAME } from '../utils/roles';
import { AmbientBackdrop, Icon, TopBar } from '../components/Ui';
import type { GameHistory, RoleKey } from '../types';

export default function History() {
  const navigate = useNavigate();
  const user = useUserStore((s) => s.user);
  const logout = useUserStore((s) => s.logout);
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

  const wins = list.filter((h) => h.result === 'win').length;
  const winRate = list.length > 0 ? Math.round((wins / list.length) * 100) : 0;

  return (
    <div className="av-page av-history-page">
      <AmbientBackdrop variant="hall" />
      <TopBar
        backHref="/lobby"
        backLabel="返回大厅"
        userName={user?.username}
        onLogout={async () => {
          await logout();
          navigate('/login');
        }}
      />

      <main className="av-wrap av-history-shell">
        <header className="av-history-head">
          <div>
            <div className="av-eyebrow">
              <span className="av-eyebrow-line" />
              CHRONICLES OF THE ROUND TABLE
            </div>
            <h1 className="av-page-title">
              对局编年史<span>。</span>
            </h1>
            <p className="av-history-lede">
              每一局圆桌都已写入史册。
              <br className="av-desktop-br" />
              无论胜负，忠诚与谎言都曾在此交锋。
            </p>
          </div>
          <div className="av-history-stats" aria-label="对局统计">
            <div className="av-stat">
              <span>对局</span>
              <strong>{list.length}</strong>
            </div>
            <div className="av-stat is-win">
              <span>胜利</span>
              <strong>{wins}</strong>
            </div>
            <div className="av-stat">
              <span>胜率</span>
              <strong>
                {list.length > 0 ? winRate : '—'}
                {list.length > 0 && <small>%</small>}
              </strong>
            </div>
          </div>
        </header>

        {error && (
          <p className="av-alert" role="alert">
            <Icon name="shield" size={16} />
            <span>{error}</span>
          </p>
        )}

        {list.length === 0 ? (
          <section className="av-panel av-history-empty">
            <div className="av-empty-medallion" aria-hidden="true">
              <Icon name="scroll" size={30} />
            </div>
            <span className="av-section-kicker">NOTHING WRITTEN YET</span>
            <h2>史册仍是一片空白</h2>
            <p>第一局圆桌正在等你开启。去大厅落座，让故事从这里开始。</p>
            <button type="button" className="av-btn av-btn-primary" onClick={() => navigate('/lobby')}>
              <Icon name="sword" size={17} />
              前往大厅
              <Icon name="arrow-right" size={16} />
            </button>
          </section>
        ) : (
          <section className="av-panel av-history-panel" aria-label="对局历史记录">
            <header className="av-panel-head">
              <div>
                <span className="av-section-kicker">PAST ENCOUNTERS</span>
                <h2>过往对局</h2>
              </div>
              <span className="av-count-badge">
                <Icon name="scroll" size={14} />
                共 {list.length} 局
              </span>
            </header>

            <div className="av-history-list">
              {list.map((h, index) => {
                const won = h.result === 'win';
                const hasRoleArt = Object.prototype.hasOwnProperty.call(ROLE_NAME, h.role);
                return (
                  <article
                    key={h.id}
                    className={`av-history-row${won ? ' is-win' : ' is-loss'}`}
                  >
                    <div className="av-history-index" aria-hidden="true">
                      {String(index + 1).padStart(2, '0')}
                    </div>
                    {hasRoleArt ? (
                      <div className="av-history-role-art">
                        <img
                          src={getRoleImage(h.role as RoleKey)}
                          alt={roleDisplayName(h.role)}
                          draggable={false}
                        />
                      </div>
                    ) : (
                      <div className="av-history-role-art is-empty" aria-hidden="true">
                        <Icon name="eye" size={22} />
                      </div>
                    )}
                    <div className="av-history-main">
                      <div className="av-history-role-line">
                        <strong>{roleDisplayName(h.role)}</strong>
                        <span className={`av-faction-chip is-${h.faction === 'GOOD' ? 'good' : 'evil'}`}>
                          {factionDisplayName(h.faction)}
                        </span>
                      </div>
                      <div className="av-history-date">
                        <Icon name="clock" size={13} />
                        {new Date(h.createdAt).toLocaleString('zh-CN', {
                          year: 'numeric',
                          month: '2-digit',
                          day: '2-digit',
                          hour: '2-digit',
                          minute: '2-digit',
                        })}
                      </div>
                    </div>
                    <div className={`av-history-result${won ? ' is-win' : ' is-loss'}`}>
                      <span className="av-history-result-seal" aria-hidden="true">
                        <Icon name={won ? 'check' : 'x'} size={15} />
                      </span>
                      <span>{won ? '胜利' : '失败'}</span>
                    </div>
                  </article>
                );
              })}
            </div>

            <footer className="av-history-panel-foot">
              <span>胜负已写入史册，下一局重新启程。</span>
              <button type="button" className="av-btn av-btn-ghost" onClick={() => navigate('/lobby')}>
                <Icon name="arrow-left" size={15} />
                返回大厅
              </button>
            </footer>
          </section>
        )}
      </main>

      <footer className="av-wrap av-page-foot">
        <span>AVALON</span>
        <span>以信任为剑，以谎言为盾</span>
        <span>0GANGAN.CN</span>
      </footer>
    </div>
  );
}
