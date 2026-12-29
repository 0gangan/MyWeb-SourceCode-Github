import { useState } from 'react';
import type { Meta, RoomView } from '../types';
import { BASE } from '../api';
import { Icon } from './Icons';
import { Avatar, Brand, LoadingDots } from './Visuals';

export function Lobby({
  view,
  meta,
  busy,
  busyText,
  onAddBot,
  onRemoveBot,
  onStart,
  onFillAndStart,
  onLeave,
  onOpenRules,
}: {
  view: RoomView;
  meta: Meta;
  busy: boolean;
  busyText: string;
  onAddBot: (botId?: number) => void;
  onRemoveBot: (botId: number) => void;
  onStart: () => void;
  onFillAndStart: () => void;
  onLeave: () => void;
  onOpenRules: () => void;
}) {
  const [copied, setCopied] = useState<'code' | 'link' | null>(null);
  const players = [...view.players].sort((a, b) => a.seat - b.seat);
  const filled = players.length;
  const empty = Math.max(0, view.seats - filled);
  const host = players.find((player) => player.id === view.hostId);
  const handSize = meta.handSizes[String(view.seats)] ?? 0;
  const total = meta.deckTotals[String(view.seats)] ?? 0;
  const inviteLink = `${window.location.origin}${BASE}?join=${view.code}`;
  const heading = view.isHost
    ? empty === 0
      ? '所有人已就位，可以入夜。'
      : filled === 1
        ? '牌桌已经备好，只差入夜。'
        : `还差 ${empty} 位，就座即可入夜。`
    : '牌桌已经备好，只差入夜。';
  const sub = view.isHost
    ? '你可以继续邀请好友，也可以让 AI 补上空席。人齐之后，由你亲手点亮长夜。'
    : `等待房主 ${host?.name ?? '发起人'} 开启今夜的牌局。页面会自动进入，无需刷新。`;

  const copy = async (kind: 'code' | 'link') => {
    const text = kind === 'code' ? view.code : inviteLink;
    try {
      await navigator.clipboard.writeText(text);
    } catch {
      const area = document.createElement('textarea');
      area.value = text;
      area.style.position = 'fixed';
      area.style.opacity = '0';
      document.body.appendChild(area);
      area.select();
      try { document.execCommand('copy'); } catch { /* ignore */ }
      document.body.removeChild(area);
    }
    setCopied(kind);
    window.setTimeout(() => setCopied((current) => (current === kind ? null : current)), 2200);
  };

  return (
    <div className="lobby-page">
      <div className="game-aurora" aria-hidden="true"><i /><i /><i /></div>
      <header className="app-header">
        <div className="app-header__left">
          <Brand compact subtitle="候场室 · WAITING ROOM" />
        </div>
        <div className="app-header__actions">
          <button type="button" className="btn btn--ghost btn--small" onClick={onOpenRules}>
            <Icon name="book" size={14} /> 规则
          </button>
          <button type="button" className="btn btn--ghost btn--small" onClick={onLeave} disabled={busy}>
            <Icon name="exit" size={14} /> 离席
          </button>
        </div>
      </header>

      <main className="lobby-main">
        <div className="lobby-hero">
          <div className="eyebrow">A SECRET AWAITS · 候场</div>
          <h1>{heading}</h1>
          <p>{sub}</p>
        </div>

        <section className="room-ticket">
          <div className="room-ticket__main">
            <span className="room-ticket__label">房间号</span>
            <div className="room-ticket__code" aria-label={`房间号 ${view.code}`}>{view.code}</div>
          </div>
          <div className="room-ticket__actions">
            <button type="button" className="btn btn--ghost" onClick={() => copy('code')}>
              <Icon name={copied === 'code' ? 'check' : 'copy'} size={16} />
              {copied === 'code' ? '已复制房间号' : '复制房间号'}
            </button>
            <button type="button" className="btn btn--gold" onClick={() => copy('link')}>
              <Icon name={copied === 'link' ? 'check' : 'link'} size={16} />
              {copied === 'link' ? '已复制邀请链接' : '复制邀请链接'}
            </button>
          </div>
          <span className="room-ticket__seal" aria-hidden="true">席</span>
        </section>

        <div className="lobby-grid">
          <section className="panel lobby-seats">
            <div className="panel__head">
              <div>
                <h2>入席名单</h2>
                <p>{filled} / {view.seats} 人已入席{empty > 0 ? ` · 还空着 ${empty} 席` : ' · 全员到齐'}</p>
              </div>
              <div className="seat-progress" aria-hidden="true">
                {Array.from({ length: view.seats }, (_, index) => (
                  <i key={index} className={index < filled ? 'is-filled' : ''} />
                ))}
              </div>
            </div>

            <div className="lobby-seat-list">
              {players.map((player) => (
                <div className={`lobby-seat ${player.isYou ? 'is-you' : ''}`} key={player.id}>
                  <Avatar seat={player.seat} name={player.name} size="md" />
                  <div className="lobby-seat__copy">
                    <div className="lobby-seat__name">
                      <strong>{player.name}</strong>
                      {player.isHost && <span className="status-chip status-chip--host"><Icon name="crown" size={11} /> 房主</span>}
                      {player.isYou && <span className="status-chip status-chip--you">你</span>}
                      {player.isBot && <span className="status-chip status-chip--ai"><Icon name="robot" size={11} /> AI 陪席</span>}
                    </div>
                    <span>{player.isBot ? '由房主安排 · 已就绪' : player.isHost ? '发起人 · 已就绪' : '受邀入席 · 已就绪'}</span>
                  </div>
                  {player.isBot && view.isHost ? (
                    <button
                      type="button"
                      className="icon-btn"
                      title="移除这名 AI"
                      aria-label={`移除 ${player.name}`}
                      disabled={busy}
                      onClick={() => onRemoveBot(player.id)}
                    >
                      <Icon name="trash" size={16} />
                    </button>
                  ) : (
                    <span className="lobby-seat__status">已落座</span>
                  )}
                </div>
              ))}

              {Array.from({ length: empty }, (_, index) => (
                <div className="lobby-seat lobby-seat--empty" key={`empty-${index}`}>
                  <span className="lobby-seat__empty-icon"><Icon name="plus" size={20} /></span>
                  <div className="lobby-seat__copy">
                    <div className="lobby-seat__name"><strong>空席</strong></div>
                    <span>{view.isHost ? '等待好友推门而入，或交给 AI' : '等待另一位旧友入席'}</span>
                  </div>
                  {view.isHost && view.canAddBot && (
                    <button
                      type="button"
                      className="btn btn--ghost btn--small lobby-seat__bot-btn"
                      onClick={() => onAddBot()}
                      disabled={busy}
                    >
                      <Icon name="robot" size={14} /> 邀请 AI
                    </button>
                  )}
                </div>
              ))}
            </div>

            {view.isHost ? (
              <div className="lobby-controls">
                <div className="lobby-controls__copy">
                  <strong>{view.canStart ? '全员就位，长夜可以开始了' : '好友还没到齐？'}</strong>
                  <span>{view.canStart ? '发牌、定先手与身份检查都会自动完成。' : '空席会由 AI 补满并立刻开始。'}</span>
                </div>
                <div className="lobby-controls__actions">
                  {view.canStart ? (
                    <button type="button" className="btn btn--gold btn--large" onClick={onStart} disabled={busy}>
                      {busy ? <LoadingDots label={busyText || '正在开始'} /> : <>开始今夜牌局 <Icon name="arrow" size={17} /></>}
                    </button>
                  ) : (
                    <>
                      {view.canAddBot && (
                        <button type="button" className="btn btn--ghost" onClick={() => onAddBot()} disabled={busy}>
                          <Icon name="robot" size={15} /> 邀请一位 AI
                        </button>
                      )}
                      <button type="button" className="btn btn--gold btn--large" onClick={onFillAndStart} disabled={busy || !view.canAddBot}>
                        {busy ? <LoadingDots label={busyText || '正在布置'} /> : <>补满 AI 并开始 <Icon name="arrow" size={17} /></>}
                      </button>
                    </>
                  )}
                </div>
              </div>
            ) : (
              <div className="lobby-waiting">
                <span className="pulse-dot" />
                <div>
                  <strong>等待房主开启牌局</strong>
                  <span>你不需要进行任何操作，页面会在入夜时自动进入牌桌。</span>
                </div>
              </div>
            )}
          </section>

          <aside className="lobby-side">
            <div className="info-panel">
              <span className="info-panel__icon"><Icon name="shield" size={19} /></span>
              <h3>目标</h3>
              <p>藏好最后一张身份牌，在入夜后成为最高优先级的胜者。</p>
            </div>
            <div className="info-panel">
              <span className="info-panel__icon"><Icon name="users" size={19} /></span>
              <h3>今夜人数</h3>
              <p>当前 {view.seats} 人局 · 每人 {handSize} 张牌 · 共 {total} 张 · 防腐目标值 {view.target}。</p>
            </div>
            <div className="info-panel">
              <span className="info-panel__icon"><Icon name="spark" size={19} /></span>
              <h3>先手</h3>
              <p>持有【学生会长】的玩家先手。找不到？也许它正躺在你的手里。</p>
            </div>
            <div className="info-panel info-panel--soft">
              <span className="info-panel__icon"><Icon name="lock" size={19} /></span>
              <h3>入夜前的小提醒</h3>
              <p>手牌只剩一张时会自动锁定为身份牌，不能再主动打出，也不会被技能效果移动。</p>
            </div>
          </aside>
        </div>
      </main>
    </div>
  );
}
