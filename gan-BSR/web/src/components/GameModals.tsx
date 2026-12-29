import { useEffect, useMemo, useState } from 'react';
import type { CardInstance, CardMeta, GameResult, PlayerView, PromptView, RoomView } from '../types';
import { Modal, Eyebrow } from './Modal';
import { Icon } from './Icons';
import { Avatar, CardBack, CardImage, MetaLine, MiniCard } from './Visuals';

type CardLike = CardInstance | CardMeta;

function identityKey(card: { type?: string; name?: string }) {
  return card.type || card.name || '';
}

export function CardDetailModal({
  card,
  label,
  onClose,
}: {
  card: (CardMeta & { note?: string }) | CardInstance | null;
  label?: string;
  onClose: () => void;
}) {
  if (!card) return null;
  const meta = card as CardMeta & { note?: string };
  return (
    <Modal open={Boolean(card)} onClose={onClose} className="card-detail-modal" labelledBy="card-detail-title">
      <div className="card-detail">
        <div className="card-detail__art">
          <CardImage name={card.name} image={card.image} alt={`${card.name}卡牌`} />
        </div>
        <div className="card-detail__copy">
          <Eyebrow>{label ?? (meta.type === 'TARGET' ? 'CENTRAL TARGET · 中央目标牌' : 'IDENTITY ARCHIVE · 身份档案')}</Eyebrow>
          <h2 id="card-detail-title">{card.name}</h2>
          {meta.type !== 'TARGET' && 'priority' in card && <MetaLine card={card} />}
          {meta.skill && <p className="card-detail__skill">{meta.skill}</p>}
          {meta.note && <p className="card-detail__skill">{meta.note}</p>}
          {meta.winCondition && (
            <div className="card-detail__win">
              <span>胜利条件</span>
              <p>{meta.winCondition}</p>
            </div>
          )}
          {meta.copies && <span className="card-detail__copies">牌堆中配置 {meta.copies} 张</span>}
        </div>
      </div>
    </Modal>
  );
}

export function ActionModal({
  card,
  players,
  meId,
  busy,
  onClose,
  onSubmit,
}: {
  card: CardInstance | null;
  players: PlayerView[];
  meId: number;
  busy: boolean;
  onClose: () => void;
  onSubmit: (action: 'FACE_UP' | 'HARMONY' | 'SUSPICION', targetId?: number) => void;
}) {
  const [choice, setChoice] = useState<'FACE_UP' | 'HARMONY' | 'SUSPICION' | null>(null);
  const [targetId, setTargetId] = useState<number | null>(null);

  useEffect(() => {
    if (!card) return;
    setChoice(card.type === 'CULPRIT' ? 'SUSPICION' : 'FACE_UP');
    setTargetId(null);
  }, [card?.id]);

  if (!card) return null;
  const others = players.filter((player) => player.id !== meId);
  const canFaceUp = card.type !== 'CULPRIT';
  const ready = Boolean(choice) && (choice !== 'SUSPICION' || targetId != null);

  return (
    <Modal open={Boolean(card)} onClose={busy ? undefined : onClose} className="action-modal" labelledBy="action-title">
      <div className="action-modal__top">
        <div className="action-modal__card">
          <CardImage name={card.name} image={card.image} alt={`${card.name}手牌`} />
        </div>
        <div className="action-modal__head">
          <Eyebrow>YOUR MOVE · 本回合行动</Eyebrow>
          <h2 id="action-title">{card.name}</h2>
          <MetaLine card={card} />
          <p>{card.skill}</p>
          <span className="action-modal__win">{card.winCondition}</span>
        </div>
      </div>

      <div className="action-options" role="radiogroup" aria-label="选择这张牌的去向">
        <button
          type="button"
          role="radio"
          aria-checked={choice === 'FACE_UP'}
          className={`action-option ${choice === 'FACE_UP' ? 'is-selected' : ''} ${!canFaceUp ? 'is-disabled' : ''}`}
          onClick={() => { if (canFaceUp) setChoice('FACE_UP'); }}
          disabled={!canFaceUp || busy}
        >
          <span className="action-option__icon"><Icon name="spark" size={19} /></span>
          <span>
            <strong>正面使用</strong>
            <em>{canFaceUp ? '公开这张牌，立即发动技能' : '犯人是污点身份，不能主动正面打出'}</em>
          </span>
        </button>
        <button
          type="button"
          role="radio"
          aria-checked={choice === 'HARMONY'}
          className={`action-option ${choice === 'HARMONY' ? 'is-selected' : ''}`}
          onClick={() => setChoice('HARMONY')}
          disabled={busy}
        >
          <span className="action-option__icon"><Icon name="moon" size={19} /></span>
          <span>
            <strong>背面放入遗体处理区</strong>
            <em>隐藏牌面，结算时计入 MP 合计</em>
          </span>
        </button>
        <button
          type="button"
          role="radio"
          aria-checked={choice === 'SUSPICION'}
          className={`action-option ${choice === 'SUSPICION' ? 'is-selected' : ''}`}
          onClick={() => setChoice('SUSPICION')}
          disabled={busy}
        >
          <span className="action-option__icon"><Icon name="eye" size={19} /></span>
          <span>
            <strong>背面打出疑惑牌</strong>
            <em>指向另一名玩家，结算时 MP 合计最高者将被拘禁</em>
          </span>
        </button>
      </div>

      {choice === 'SUSPICION' && (
        <div className="target-picker">
          <div className="field-label">选择疑惑牌指向的玩家</div>
          <div className="chip-row">
            {others.map((player) => (
              <button
                type="button"
                key={player.id}
                className={`choice-chip ${targetId === player.id ? 'is-selected' : ''}`}
                onClick={() => setTargetId(player.id)}
                disabled={busy}
              >
                <Avatar seat={player.seat} name={player.name} size="sm" />
                {player.name}
              </button>
            ))}
          </div>
        </div>
      )}

      <div className="modal-actions">
        <button type="button" className="btn btn--ghost" onClick={onClose} disabled={busy}>再想想</button>
        <button
          type="button"
          className="btn btn--gold"
          disabled={!ready || busy}
          onClick={() => {
            if (!choice) return;
            if (choice === 'SUSPICION' && targetId == null) return;
            onSubmit(choice, choice === 'SUSPICION' ? targetId ?? undefined : undefined);
          }}
        >
          {busy ? '正在落子…' : '确认行动'} <Icon name="arrow" size={16} />
        </button>
      </div>
    </Modal>
  );
}

function PromptCardPicker({
  ids,
  hand,
  value,
  onChange,
  badges,
  disabled,
}: {
  ids: string[];
  hand: CardInstance[];
  value: string | null;
  onChange: (id: string) => void;
  badges?: Record<string, string>;
  disabled: boolean;
}) {
  const map = new Map(hand.map((card) => [card.id, card]));
  return (
    <div className="prompt-card-grid">
      {ids.map((id) => {
        const card = map.get(id);
        if (!card) return null;
        return (
          <button
            type="button"
            key={id}
            className={`prompt-card ${value === id ? 'is-selected' : ''}`}
            onClick={() => onChange(id)}
            disabled={disabled}
            aria-pressed={value === id}
          >
            <span className="prompt-card__frame">
              <CardImage name={card.name} image={card.image} alt={card.name} />
              {value === id && <span className="prompt-card__tick"><Icon name="check" size={12} strokeWidth={2.4} /></span>}
            </span>
            <span className="prompt-card__name">{card.name}</span>
            {badges?.[id] && <em className="prompt-card__badge">{badges[id]}</em>}
          </button>
        );
      })}
    </div>
  );
}

export function PromptModal({
  prompt,
  view,
  busy,
  onAnswer,
}: {
  prompt: PromptView | null;
  view: RoomView;
  busy: boolean;
  onAnswer: (answer: Record<string, unknown>) => void;
}) {
  const [state, setState] = useState<Record<string, any>>({});

  useEffect(() => {
    if (!prompt) return;
    setState(prompt.kind === 'scholar_signal' && prompt.data?.mandatory ? { signal: true } : {});
  }, [prompt?.id, prompt?.kind, prompt?.data?.mandatory]);

  const me = view.players.find((player) => player.isYou);
  const hand = useMemo(() => me?.hand ?? [], [me?.hand]);
  if (!prompt) return null;
  const d = prompt.data ?? {};
  const byId = new Map(view.players.map((player) => [player.id, player]));
  const set = (patch: Record<string, any>) => setState((previous) => ({ ...previous, ...patch }));

  let body: JSX.Element | null = null;
  let answer: Record<string, unknown> | null = null;

  if (prompt.kind === 'accomplice_choose') {
    const sources: { id: number; name: string; count: number }[] = d.sources ?? [];
    const sourceId = state.sourceId as number | undefined;
    const source = sources.find((item) => item.id === sourceId);
    const destinations = view.players.filter((player) => player.id !== sourceId);
    body = (
      <>
        <div className="prompt-step">
          <div className="field-label">① 选择要转移的疑惑牌属于谁</div>
          <div className="chip-row">
            {sources.map((item) => (
              <button
                type="button"
                key={item.id}
                className={`choice-chip ${sourceId === item.id ? 'is-selected' : ''}`}
                onClick={() => set({ sourceId: item.id, cardIndex: 0, destinationId: state.destinationId === item.id ? undefined : state.destinationId })}
                disabled={busy}
              >
                {item.name} <span className="chip-count">{item.count}</span>
              </button>
            ))}
          </div>
        </div>
        {source && source.count > 1 && (
          <div className="prompt-step">
            <div className="field-label">② 选择其中一张（牌面不可见）</div>
            <div className="chip-row">
              {Array.from({ length: source.count }, (_, index) => (
                <button
                  type="button"
                  key={index}
                  className={`choice-chip ${state.cardIndex === index ? 'is-selected' : ''}`}
                  onClick={() => set({ cardIndex: index })}
                  disabled={busy}
                >
                  第 {index + 1} 张
                </button>
              ))}
            </div>
          </div>
        )}
        {source && (
          <div className="prompt-step">
            <div className="field-label">③ 转移给另一名玩家</div>
            <div className="chip-row">
              {destinations.map((player) => (
                <button
                  type="button"
                  key={player.id}
                  className={`choice-chip ${state.destinationId === player.id ? 'is-selected' : ''}`}
                  onClick={() => set({ destinationId: player.id })}
                  disabled={busy}
                >
                  {player.name}
                </button>
              ))}
            </div>
          </div>
        )}
      </>
    );
    if (sourceId != null && state.cardIndex != null && state.destinationId != null) {
      answer = { sourceId, cardIndex: state.cardIndex, destinationId: state.destinationId };
    }
  } else if (prompt.kind === 'committee_choose') {
    const targets: number[] = d.targets ?? [];
    const cards: string[] = d.cards ?? [];
    body = (
      <>
        <div className="prompt-step">
          <div className="field-label">① 选择交换对象</div>
          <div className="chip-row">
            {targets.map((id) => {
              const target = byId.get(id);
              return target ? (
                <button
                  type="button"
                  key={id}
                  className={`choice-chip ${state.targetId === id ? 'is-selected' : ''}`}
                  onClick={() => set({ targetId: id })}
                  disabled={busy}
                >
                  <Avatar seat={target.seat} name={target.name} size="sm" /> {target.name}
                </button>
              ) : null;
            })}
          </div>
        </div>
        <div className="prompt-step">
          <div className="field-label">② 从你的手牌中选择要交换出去的一张</div>
          <PromptCardPicker ids={cards} hand={hand} value={state.cardId ?? null} onChange={(id) => set({ cardId: id })} disabled={busy} />
        </div>
      </>
    );
    if (state.targetId != null && state.cardId) answer = { targetId: state.targetId, cardId: state.cardId };
  } else if (prompt.kind === 'committee_target') {
    const cards: string[] = d.cards ?? [];
    body = (
      <div className="prompt-step">
        <div className="field-label">{d.actorName} 选择了你，请选择要交给对方的手牌</div>
        <PromptCardPicker ids={cards} hand={hand} value={state.cardId ?? null} onChange={(id) => set({ cardId: id })} disabled={busy} />
      </div>
    );
    if (state.cardId) answer = { cardId: state.cardId };
  } else if (prompt.kind === 'scholar_signal') {
    const mandatory = Boolean(d.mandatory);
    body = (
      <>
        <div className="scholar-scene">
          <div className="scholar-eye"><Icon name="eye" size={28} /></div>
          <p>{d.reason || prompt.text}</p>
        </div>
        <div className="signal-options">
          <button
            type="button"
            className={`signal-option ${state.signal === true ? 'is-selected' : ''}`}
            onClick={() => set({ signal: true })}
            disabled={busy}
          >
            <span className="signal-option__dot" />
            <span>
              <strong>伸舌示意</strong>
              <em>{mandatory ? '你是犯人。根据规则，你必须向秀才示意。' : '伪装成犯人，让秀才看到你示意。'}</em>
            </span>
          </button>
          <button
            type="button"
            className={`signal-option ${state.signal === false ? 'is-selected' : ''}`}
            onClick={() => set({ signal: false })}
            disabled={busy || mandatory}
          >
            <span className="signal-option__dot" />
            <span>
              <strong>保持沉默</strong>
              <em>{mandatory ? '犯人不能保持沉默。' : '不向秀才暴露自己，其他人不会知道你的选择。'}</em>
            </span>
          </button>
        </div>
      </>
    );
    if (state.signal === true || state.signal === false) answer = { signal: state.signal };
  } else if (prompt.kind === 'discipline_target') {
    const targets: number[] = d.targets ?? [];
    body = (
      <div className="prompt-step">
        <div className="field-label">选择要查看手牌的玩家</div>
        <div className="chip-row">
          {targets.map((id) => {
            const target = byId.get(id);
            return target ? (
              <button
                type="button"
                key={id}
                className={`choice-chip ${state.targetId === id ? 'is-selected' : ''}`}
                onClick={() => set({ targetId: id })}
                disabled={busy}
              >
                <Avatar seat={target.seat} name={target.name} size="sm" /> {target.name}
              </button>
            ) : null;
          })}
        </div>
        <p className="prompt-hint"><Icon name="lock" size={13} /> 查看结果只会记入你的「私密线索」，对方不会收到提示。</p>
      </div>
    );
    if (state.targetId != null) answer = { targetId: state.targetId };
  } else if (prompt.kind === 'health_choose') {
    const targets: { id: number; name: string; cards: CardInstance[] }[] = d.targets ?? [];
    body = (
      <div className="prompt-step">
        {targets.map((target) => (
          <div className="health-target" key={target.id}>
            <div className="field-label">{target.name} 面前的正面牌 <span>选择一张取走</span></div>
            <div className="prompt-card-grid prompt-card-grid--compact">
              {target.cards.map((card) => {
                const selected = state.targetId === target.id && state.cardId === card.id;
                return (
                  <button
                    type="button"
                    key={card.id}
                    className={`prompt-card ${selected ? 'is-selected' : ''}`}
                    onClick={() => set({ targetId: target.id, cardId: card.id })}
                    disabled={busy}
                    aria-pressed={selected}
                  >
                    <span className="prompt-card__frame">
                      <CardImage name={card.name} image={card.image} alt={card.name} />
                      {selected && <span className="prompt-card__tick"><Icon name="check" size={12} strokeWidth={2.4} /></span>}
                    </span>
                    <span className="prompt-card__name">{card.name}</span>
                    <em className="prompt-card__badge">MP {card.mp}</em>
                  </button>
                );
              })}
            </div>
          </div>
        ))}
      </div>
    );
    if (state.targetId != null && state.cardId) answer = { targetId: state.targetId, cardId: state.cardId };
  } else if (prompt.kind === 'lady_choose') {
    const targets: number[] = d.targets ?? [];
    body = (
      <>
        <div className="prompt-step">
          <div className="field-label">选择要随机抽取手牌的玩家</div>
          <div className="chip-row">
            {targets.map((id) => {
              const target = byId.get(id);
              return target ? (
                <button
                  type="button"
                  key={id}
                  className={`choice-chip ${state.targetId === id ? 'is-selected' : ''}`}
                  onClick={() => set({ targetId: id })}
                  disabled={busy}
                >
                  <Avatar seat={target.seat} name={target.name} size="sm" /> {target.name}
                </button>
              ) : null;
            })}
          </div>
        </div>
        <p className="prompt-hint"><Icon name="spark" size={13} /> 系统会从对方手牌中随机抽取 1 张加入你的手牌；随后你再交还 1 张。</p>
      </>
    );
    if (state.targetId != null) answer = { targetId: state.targetId };
  } else if (prompt.kind === 'lady_return') {
    const cards: string[] = d.cards ?? [];
    const badges: Record<string, string> = {};
    if (d.drawnId) badges[d.drawnId] = '刚抽到';
    body = (
      <div className="prompt-step">
        <div className="field-label">从 {d.targetName} 处抽到了 1 张牌，选择要交给对方的手牌</div>
        <PromptCardPicker ids={cards} hand={hand} value={state.cardId ?? null} onChange={(id) => set({ cardId: id })} badges={badges} disabled={busy} />
      </div>
    );
    if (state.cardId) answer = { cardId: state.cardId };
  } else if (prompt.kind === 'homeward_swap') {
    const zone: { index: number; ownerName: string; ownerSeat: number }[] = d.zone ?? [];
    const cards: string[] = d.cards ?? [];
    body = (
      <>
        <div className="prompt-step">
          <div className="field-label">① 选择遗体处理区中要替换的牌（背面）</div>
          <div className="zone-pick-row">
            {zone.map((slot) => (
              <button
                type="button"
                key={slot.index}
                className={`zone-slot-pick ${state.zoneIndex === slot.index ? 'is-selected' : ''}`}
                onClick={() => set({ zoneIndex: slot.index })}
                disabled={busy}
                aria-pressed={state.zoneIndex === slot.index}
              >
                <CardBack index={slot.index} small />
                <span>{slot.ownerName} 放入</span>
              </button>
            ))}
          </div>
        </div>
        <div className="prompt-step">
          <div className="field-label">② 从你的手牌中选择要放入遗体处理区的牌</div>
          <PromptCardPicker ids={cards} hand={hand} value={state.cardId ?? null} onChange={(id) => set({ cardId: id })} disabled={busy} />
        </div>
      </>
    );
    if (state.zoneIndex != null && state.cardId) answer = { zoneIndex: state.zoneIndex, cardId: state.cardId };
  } else if (prompt.kind === 'news_pass') {
    const cards: string[] = d.cards ?? [];
    body = (
      <div className="prompt-step">
        <div className="prompt-pass-note">
          <Icon name="send" size={17} /> 选择 1 张手牌背面朝下，传给 <strong>{d.nextName}</strong>
        </div>
        <PromptCardPicker ids={cards} hand={hand} value={state.cardId ?? null} onChange={(id) => set({ cardId: id })} disabled={busy} />
      </div>
    );
    if (state.cardId) answer = { cardId: state.cardId };
  } else if (prompt.kind === 'infected_take') {
    const zone: { index: number; ownerName: string; ownerSeat: number }[] = d.zone ?? [];
    body = (
      <div className="prompt-step">
        <div className="field-label">选择遗体处理区中要取回的背面牌</div>
        <div className="zone-pick-row">
          {zone.map((slot) => (
            <button
              type="button"
              key={slot.index}
              className={`zone-slot-pick ${state.zoneIndex === slot.index ? 'is-selected' : ''}`}
              onClick={() => set({ zoneIndex: slot.index })}
              disabled={busy}
              aria-pressed={state.zoneIndex === slot.index}
            >
              <CardBack index={slot.index} small />
              <span>{slot.ownerName} 放入</span>
            </button>
          ))}
        </div>
        <p className="prompt-hint"><Icon name="info" size={13} /> 取回前不会公开牌面；取回后加入你的手牌。</p>
      </div>
    );
    if (state.zoneIndex != null) answer = { zoneIndex: state.zoneIndex };
  } else {
    body = <p className="prompt-hint">{prompt.text}</p>;
  }

  return (
    <Modal open={Boolean(prompt)} className="prompt-modal" labelledBy="prompt-title">
      <header className="modal-head modal-head--prompt">
        <Eyebrow>PRIVATE PROMPT · 仅你可见</Eyebrow>
        <h2 id="prompt-title">{prompt.title}</h2>
        <p>{prompt.text}</p>
      </header>
      <div className="prompt-body">{body}</div>
      <div className="prompt-footer">
        <span className="prompt-privacy"><Icon name="lock" size={13} /> 其他玩家只会看到「等待技能结算」。</span>
        <button
          type="button"
          className="btn btn--gold"
          disabled={!answer || busy}
          onClick={() => { if (answer) onAnswer(answer); }}
        >
          {busy ? '正在提交…' : '确认选择'} <Icon name="arrow" size={16} />
        </button>
      </div>
    </Modal>
  );
}

export function ResultModal({
  result,
  meId,
  isHost,
  busy,
  onRematch,
  onLeave,
}: {
  result: GameResult;
  meId: number;
  isHost: boolean;
  busy: boolean;
  onRematch: () => void;
  onLeave: () => void;
}) {
  const winningNames = result.identities.filter((identity) => result.winnerIds.includes(identity.playerId)).map((identity) => identity.name);
  const meWon = result.winnerIds.includes(meId);
  const noWinner = result.winnerIds.length === 0;
  const title = noWinner ? '长夜仍未结束' : meWon ? '你等到了她的醒来' : '这一夜，有了答案';
  const subtitle = noWinner
    ? '没有任何身份的胜利条件被满足。'
    : meWon
      ? winningNames.filter((name, index, arr) => arr.indexOf(name) === index).length > 1
        ? `你与${winningNames.filter((name) => name !== result.identities.find((identity) => identity.playerId === meId)?.name).join('、')}一同获胜。`
        : '你等到了属于你的结局。'
      : `获胜者：${winningNames.join('、')}`;
  const detainedNames = result.suspicion.filter((item) => item.detained).map((item) => item.name);

  return (
    <Modal open className="result-modal" labelledBy="result-title">
      <div className="result-scroll">
        <header className="result-head">
          <span className="result-head__seal"><Icon name={noWinner ? 'moon' : meWon ? 'spark' : 'snow'} size={24} /></span>
          <Eyebrow>THE NIGHT ENDS · 终幕 · 结算</Eyebrow>
          <h2 id="result-title">{title}</h2>
          <p className="result-sub">{subtitle}</p>
          {result.winningPriority != null && (
            <span className="result-priority">本局由优先级 {result.winningPriority} 的获胜条件定下结局</span>
          )}
          <p className="result-explain">{result.explanation}</p>
        </header>

        <section className="result-section">
          <div className="result-section__head">
            <div>
              <Eyebrow>PRESERVATION</Eyebrow>
              <h3>遗体处理区</h3>
            </div>
            <div className="result-section__total">
              <span>MP 总和</span>
              <strong>{result.harmonyTotal}</strong>
              <span>/ 目标 {result.target}</span>
              <em className={result.harmonySuccess ? 'is-success' : 'is-fail'}>
                {result.harmonySuccess ? '处理成功' : '处理失败'}
              </em>
            </div>
          </div>
          {result.harmonyCards.length === 0 ? (
            <p className="result-empty">没有牌进入遗体处理区。</p>
          ) : (
            <div className="result-card-grid">
              {result.harmonyCards.map((card, index) => (
                <div className="result-mini" key={`${card.id}-${index}`}>
                  <div className="result-mini__art"><MiniCard card={card} muted /></div>
                  <div>
                    <strong>{card.name}</strong>
                    <span>{card.ownerName} 放入</span>
                    <em>MP {card.mp}</em>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="result-section">
          <div className="result-section__head">
            <div>
              <Eyebrow>SUSPICION</Eyebrow>
              <h3>疑惑与拘禁</h3>
            </div>
            <span className="result-section__aside">
              {detainedNames.length ? `${detainedNames.join('、')} 被拘禁。` : '无人被拘禁。'}
            </span>
          </div>
          <div className="suspicion-list">
            {result.suspicion.map((row) => (
              <div className={`suspicion-row ${row.detained ? 'is-detained' : ''}`} key={row.playerId}>
                <div className="suspicion-row__person">
                  <Avatar seat={row.seat} name={row.name} size="sm" />
                  <strong>{row.name}</strong>
                  {row.detained && <span className="status-chip status-chip--danger">已拘禁</span>}
                </div>
                <span className="suspicion-row__total">疑惑值 {row.total}</span>
                <div className="suspicion-row__cards">
                  {row.cards.length === 0 ? (
                    <span className="result-empty">没有疑惑牌</span>
                  ) : row.cards.map((card, index) => (
                    <span className="suspicion-chip" key={`${card.id}-${index}`} title={`${card.name} MP ${card.mp}`}>
                      <MiniCard card={card} muted /> <em>{card.mp > 0 ? `+${card.mp}` : card.mp}</em>
                    </span>
                  ))}
                </div>
              </div>
            ))}
          </div>
        </section>

        <section className="result-section">
          <div className="result-section__head">
            <div>
              <Eyebrow>TRUE IDENTITIES</Eyebrow>
              <h3>身份揭晓</h3>
            </div>
            <span className="result-section__aside">最后一张手牌才是最终身份</span>
          </div>
          <div className="identity-result-grid">
            {result.identities.map((identity) => (
              <article className={`identity-result ${identity.winner ? 'is-winner' : ''}`} key={identity.playerId}>
                <div className="identity-result__art">
                  <CardImage name={identity.nameCard} image={identity.image} alt={`${identity.nameCard}身份牌`} />
                </div>
                <div className="identity-result__copy">
                  <div className="identity-result__person">
                    <Avatar seat={identity.seat} name={identity.name} size="sm" />
                    <strong>{identity.name}</strong>
                    {identity.winner && <span className="status-chip status-chip--win">胜者</span>}
                    {identity.detained && <span className="status-chip status-chip--danger">已拘禁</span>}
                  </div>
                  <h4>{identity.nameCard}</h4>
                  <MetaLine card={identity} />
                  <p>{identity.winCondition}</p>
                </div>
              </article>
            ))}
          </div>
        </section>

        <footer className="result-footer">
          <p><Icon name="info" size={14} /> {result.explanation}</p>
          <div className="result-footer__actions">
            {isHost ? (
              <button type="button" className="btn btn--gold" onClick={onRematch} disabled={busy}>
                {busy ? '正在重开…' : '再来一局'} <Icon name="refresh" size={16} />
              </button>
            ) : (
              <span className="result-wait">等待房主开启下一局，牌桌会自动更新。</span>
            )}
            <button type="button" className="btn btn--ghost" onClick={onLeave} disabled={busy}>
              <Icon name="exit" size={15} /> 离开牌桌
            </button>
          </div>
        </footer>
      </div>
    </Modal>
  );
}

export function cardDisplayKey(card: CardLike) {
  return identityKey(card);
}
