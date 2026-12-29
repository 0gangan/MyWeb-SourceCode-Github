import { useEffect, useMemo, useRef, useState } from 'react';
import type { CardInstance, LogEntry, Meta, RoomView } from '../types';
import { CardImage, CardBack, HandCard, MetaLine, MiniCard, Avatar, Brand, LockBadge, PlayerBadge } from './Visuals';
import { Icon } from './Icons';
import { ActionModal, CardDetailModal, PromptModal, ResultModal } from './GameModals';

const LOG_KIND_LABEL: Record<string, string> = {
  action: '出牌',
  skill: '技能',
  turn: '轮次',
  system: '局势',
  result: '结算',
  alert: '警示',
};

function LogPanel({ view, highlightSeqs }: { view: RoomView; highlightSeqs: Set<number> }) {
  const logs = [...view.logs].sort((a, b) => b.seq - a.seq);
  return (
    <section className="side-panel side-panel--logs">
      <div className="side-panel__head">
        <h3>牌桌记录</h3>
        <span>{logs.length} 条</span>
      </div>
      <div className="log-list" role="log" aria-label="牌桌公开记录">
        {logs.map((entry) => (
          <div
            className={`log-entry log-entry--${entry.kind.toLowerCase()} ${highlightSeqs.has(entry.seq) ? 'is-fresh' : ''}`}
            key={entry.seq}
          >
            <span className="log-entry__round">R{entry.round}</span>
            <p>{entry.text}</p>
          </div>
        ))}
      </div>
    </section>
  );
}

function NotesPanel({ view }: { view: RoomView }) {
  const notes = [...view.notes].sort((a, b) => b.seq - a.seq);
  return (
    <section className="side-panel side-panel--notes">
      <div className="side-panel__head">
        <h3>你的私密线索</h3>
        <span>{notes.length} 条</span>
      </div>
      {notes.length === 0 ? (
        <div className="notes-empty">
          <span><Icon name="spark" size={18} /></span>
          <p>你通过技能获得的私密线索会记录在这里。</p>
          <em>例如查看了谁的手牌、看到了谁向秀才示意。</em>
        </div>
      ) : (
        <div className="note-list">
          {notes.map((note) => (
            <div className="note-entry" key={note.seq}>
              <span className="log-entry__round">R{note.round}</span>
              <p>{note.text}</p>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

export function Game({
  view,
  meta,
  busy,
  onAction,
  onPrompt,
  onRematch,
  onLeave,
  onOpenRules,
}: {
  view: RoomView;
  meta: Meta;
  busy: boolean;
  onAction: (cardId: string, action: 'FACE_UP' | 'HARMONY' | 'SUSPICION', targetId?: number) => void;
  onPrompt: (promptId: string, answer: Record<string, unknown>) => void;
  onRematch: () => void;
  onLeave: () => void;
  onOpenRules: () => void;
}) {
  const [selectedCardId, setSelectedCardId] = useState<string | null>(null);
  const [detailCard, setDetailCard] = useState<CardInstance | null>(null);
  const [mobilePanel, setMobilePanel] = useState<'logs' | 'notes' | null>(null);
  const [freshLogs, setFreshLogs] = useState<LogEntry[]>([]);
  const logCursorRef = useRef<{ code: string; seq: number } | null>(null);

  const players = [...view.players].sort((a, b) => a.seat - b.seat);
  const me = players.find((player) => player.isYou);
  const current = players.find((player) => player.id === view.currentPlayerId);
  const hand = me?.hand ?? [];
  const selectedCard = hand.find((card) => card.id === selectedCardId) ?? null;
  const sortedLogs = useMemo(() => [...view.logs].sort((a, b) => b.seq - a.seq), [view.logs]);
  const freshSeqs = useMemo(() => new Set(freshLogs.map((entry) => entry.seq)), [freshLogs]);
  const latestInformative = sortedLogs.find((entry) => entry.kind !== 'turn') ?? sortedLogs[0] ?? null;
  const activity = freshLogs[0] ?? latestInformative;
  const isFreshActivity = freshLogs.length > 0;
  const isBotTurn = Boolean(
    view.status === 'playing' && !view.canAct && !view.prompt && !view.waitingForOthers
    && current?.isBot,
  );

  useEffect(() => {
    if (selectedCardId && !view.canAct) setSelectedCardId(null);
  }, [view.canAct, view.version, selectedCardId]);

  useEffect(() => {
    setMobilePanel(null);
  }, [view.status, view.version]);

  // 每收到一个更高的牌局版本，就把新增的公开日志加入“刚刚发生”。
  // 首次载入、切换房间和重赛（日志序号重置）只建立新基线，不把旧记录当成刚发生。
  useEffect(() => {
    const maxSeq = view.logs.reduce((max, entry) => Math.max(max, entry.seq), 0);
    const previous = logCursorRef.current;
    if (!previous || previous.code !== view.code || maxSeq < previous.seq) {
      logCursorRef.current = { code: view.code, seq: maxSeq };
      setFreshLogs([]);
      return;
    }
    if (maxSeq === previous.seq) return;
    logCursorRef.current = { code: view.code, seq: maxSeq };
    const added = view.logs
      .filter((entry) => entry.seq > previous.seq && entry.kind !== 'turn')
      .sort((a, b) => b.seq - a.seq);
    if (added.length > 0) setFreshLogs(added);
  }, [view.code, view.version, view.logs]);

  // 新动态闪烁片刻后回到普通日志状态；若新步骤接连到来，则每次重新计时。
  useEffect(() => {
    if (freshLogs.length === 0) return;
    const timer = window.setTimeout(() => setFreshLogs([]), 12000);
    return () => window.clearTimeout(timer);
  }, [freshLogs]);

  const waitingCopy = (() => {
    if (view.canAct) return { main: '轮到你行动', helper: '先看「最新动态」确认刚才发生了什么，再选择手牌' };
    if (view.prompt) return { main: '等待你完成技能选择', helper: '这张牌桌正在等你的回应' };
    if (view.waitingForOthers) return { main: '正在等待其他玩家完成技能选择…', helper: '结果会逐条显示在「最新动态」中' };
    if (isBotTurn && current) return { main: `${current.name} 正在行动…`, helper: 'AI 会一步一步行动，最新动态会同步更新' };
    if (current) return { main: `等待 ${current.name} 行动…`, helper: '最新动态会同步更新' };
    return { main: '长夜已至', helper: '正在结算本局' };
  })();

  const submitAction = (action: 'FACE_UP' | 'HARMONY' | 'SUSPICION', targetId?: number) => {
    if (!selectedCard) return;
    const cardId = selectedCard.id;
    setSelectedCardId(null);
    onAction(cardId, action, targetId);
  };

  return (
    <div className="game-page">
      <div className="game-aurora" aria-hidden="true"><i /><i /><i /></div>
      <header className="game-header">
        <div className="game-header__brand">
          <Brand compact subtitle={`牌桌 ID · ${view.code}`} />
        </div>
        <div className="game-header__meta">
          <span className="pill">第 {view.round} 轮</span>
          <span className="pill">{view.seats} 人局 · 目标 {view.target}</span>
        </div>
        <div className="game-header__actions">
          <button type="button" className="btn btn--ghost btn--small mobile-quick" onClick={() => setMobilePanel(mobilePanel === 'logs' ? null : 'logs')}>
            <Icon name="chat" size={14} /> <span>日志</span>
          </button>
          <button type="button" className="btn btn--ghost btn--small mobile-quick" onClick={() => setMobilePanel(mobilePanel === 'notes' ? null : 'notes')}>
            <Icon name="eye" size={14} /> <span>线索</span>
          </button>
          <button type="button" className="btn btn--ghost btn--small" onClick={onOpenRules}>
            <Icon name="book" size={14} /> <span>规则</span>
          </button>
          <button type="button" className="btn btn--ghost btn--small" onClick={onLeave} disabled={busy}>
            <Icon name="exit" size={14} /> <span>离席</span>
          </button>
        </div>
      </header>

      <main className="game-layout">
        <div className="game-main">
          <div className={`turn-banner ${view.canAct ? 'is-you' : ''} ${isBotTurn ? 'is-ai' : ''}`}>
            <span className="turn-banner__dot" />
            <strong>{waitingCopy.main}</strong>
            <span>{waitingCopy.helper}</span>
          </div>

          {activity && (
            <section
              className={`activity-strip ${isFreshActivity ? 'is-fresh' : ''}`}
              role="status"
              aria-live="polite"
              aria-atomic="true"
              aria-label="最新公开动态"
            >
              <div className="activity-strip__label">
                <span className="activity-strip__beacon" aria-hidden="true" />
                <div>
                  <small>JUST HAPPENED</small>
                  <strong>{isFreshActivity ? '刚刚发生' : '最新动态'}</strong>
                </div>
              </div>
              <div
                className="activity-strip__body"
                key={activity.seq}
              >
                <span className={`activity-tag activity-tag--${activity.kind.toLowerCase()}`}>
                  {LOG_KIND_LABEL[activity.kind] ?? '动态'}
                </span>
                <p>{activity.text}</p>
                {freshLogs.length > 1 && (
                  <span className="activity-strip__more">同一步共 {freshLogs.length} 条新记录</span>
                )}
              </div>
            </section>
          )}

          <section className="players-grid" aria-label="玩家席位">
            {players.map((player) => (
              <article
                className={`player-card ${player.isYou ? 'is-you' : ''} ${player.isCurrent && view.status === 'playing' ? 'is-current' : ''} ${player.locked ? 'is-locked' : ''}`}
                key={player.id}
              >
                <div className="player-card__head">
                  <Avatar seat={player.seat} name={player.name} size="md" />
                  <div className="player-card__who">
                    <div className="player-card__name">
                      <strong>{player.name}</strong>
                      {player.isCurrent && view.status === 'playing' && <span className="status-chip status-chip--active">行动中</span>}
                    </div>
                    <div className="player-card__badges">
                      <PlayerBadge player={player} />
                      {player.locked && <LockBadge />}
                    </div>
                  </div>
                  <span className="hand-count" title={`手牌 ${player.handCount} 张`}>
                    <Icon name="users" size={14} /> {player.handCount}
                  </span>
                </div>

                <div className="player-card__rows">
                  <div className="player-row">
                    <span className="player-row__label">正面使用</span>
                    <div className="player-row__played">
                      {player.played.length === 0 ? (
                        <em>—</em>
                      ) : (
                        player.played.map((card) => (
                          <MiniCard key={card.id} card={card} onClick={() => setDetailCard(card)} />
                        ))
                      )}
                    </div>
                  </div>
                  <div className="player-row">
                    <span className="player-row__label">疑惑牌</span>
                    <div className="player-row__suspicion">
                      {player.suspicionCount === 0 ? (
                        <em>—</em>
                      ) : (
                        <>
                          {Array.from({ length: Math.min(player.suspicionCount, 5) }, (_, index) => (
                            <CardBack key={index} small tilt={index % 2 === 0 ? -4 : 4} />
                          ))}
                          {player.suspicionCount > 5 && <span className="suspicion-more">+{player.suspicionCount - 5}</span>}
                          <span className="suspicion-count">{player.suspicionCount} 张</span>
                        </>
                      )}
                    </div>
                  </div>
                </div>
                {player.locked && <span className="player-card__locked-note">最后一张手牌已锁为最终身份</span>}
              </article>
            ))}
          </section>

          <section className="zone-panel">
            <div className="zone-panel__cover">
              <CardImage name={meta.targetCard.name} image={meta.targetCard.image} alt="遗体少女目标牌" />
            </div>
            <div className="zone-panel__copy">
              <div className="eyebrow">PRESERVATION ZONE</div>
              <h2>遗体处理区</h2>
              <p>已封存 <strong>{view.harmonyCount}</strong> 张牌 · 翻开后 MP 总和需达到 <strong>{view.target}</strong></p>
            </div>
            <div className="zone-panel__stats">
              <div><span>目标</span><strong>{view.target}</strong></div>
              <div><span>在区</span><strong>{view.harmonyCount}</strong></div>
            </div>
            <div className="zone-panel__cards">
              {view.harmony.length === 0 ? (
                <div className="zone-empty">
                  <strong>防腐区还是空的</strong>
                  <span>背面押入的手牌会在这里等待最终揭幕</span>
                </div>
              ) : (
                view.harmony.map((slot, index) => (
                  <div className="zone-card" key={`${slot.ownerSeat}-${index}`}>
                    <CardBack index={index} />
                    <span>{slot.ownerName} 放入</span>
                  </div>
                ))
              )}
            </div>
          </section>

          <section className="hand-panel">
            <div className="hand-panel__head">
              <div>
                <div className="eyebrow">YOUR HAND</div>
                <h2>你的手牌 <span>{hand.length}</span></h2>
              </div>
              <span className="hand-panel__hint">
                {me?.locked ? '身份已锁定，等待终幕' : view.canAct ? '点击一张手牌开始行动' : '等待你的回合'}
              </span>
            </div>
            <div className="hand-row" role="list" aria-label="你的手牌">
              {hand.map((card, index) => (
                <HandCard
                  key={card.id}
                  card={card}
                  index={index}
                  active={view.canAct}
                  disabled={!view.canAct || busy || view.status !== 'playing'}
                  onClick={() => setSelectedCardId(card.id)}
                />
              ))}
              {hand.length === 0 && <div className="hand-empty">已无手牌</div>}
            </div>
            <div className="hand-panel__foot">
              <Icon name="moon" size={13} />
              正面使用会公开这张牌并触发技能；背面打出不公开，直到结算时才翻开。
            </div>
          </section>
        </div>

        <aside className="game-aside">
          <LogPanel view={view} highlightSeqs={freshSeqs} />
          <NotesPanel view={view} />
        </aside>
      </main>

      {mobilePanel && (
        <div className="mobile-drawer-backdrop" onClick={() => setMobilePanel(null)}>
          <div className="mobile-drawer" onClick={(event) => event.stopPropagation()}>
            <div className="mobile-drawer__head">
              <strong>{mobilePanel === 'logs' ? '牌桌记录' : '你的私密线索'}</strong>
              <button type="button" className="icon-btn" onClick={() => setMobilePanel(null)} aria-label="关闭">
                <Icon name="close" size={18} />
              </button>
            </div>
            <div className="mobile-drawer__body">
              {mobilePanel === 'logs'
                ? <LogPanel view={view} highlightSeqs={freshSeqs} />
                : <NotesPanel view={view} />}
            </div>
          </div>
        </div>
      )}

      {selectedCard && view.status === 'playing' && (
        <ActionModal
          card={selectedCard}
          players={players}
          meId={view.you.id}
          busy={busy}
          onClose={() => setSelectedCardId(null)}
          onSubmit={submitAction}
        />
      )}

      {view.prompt && view.status === 'playing' && (
        <PromptModal prompt={view.prompt} view={view} busy={busy} onAnswer={(answer) => onPrompt(view.prompt!.id, answer)} />
      )}

      {view.result && view.status === 'finished' && (
        <ResultModal
          result={view.result}
          meId={view.you.id}
          isHost={view.isHost}
          busy={busy}
          onRematch={onRematch}
          onLeave={onLeave}
        />
      )}

      <CardDetailModal card={detailCard} label="PLAYED CARD · 已公开的牌" onClose={() => setDetailCard(null)} />
    </div>
  );
}
