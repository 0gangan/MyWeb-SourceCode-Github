import { useEffect, useMemo, useState } from 'react';
import type { CardMeta, Me, Meta } from '../types';
import { assetUrl } from '../api';
import { ROLE_ORDER, SEAT_LABELS } from '../rules';
import { Icon } from './Icons';
import { Avatar, Brand, CardImage, GAME_EN_TITLE, LoadingDots, MetaLine } from './Visuals';
import { CardDetailModal } from './GameModals';

type Tab = 'ai' | 'create' | 'join';
type DetailCard = (CardMeta & { note?: string }) | null;

export function Landing({
  meta,
  me,
  busy,
  busyText,
  initialCode = '',
  onCreateRoom,
  onQuickPlay,
  onJoin,
  onOpenRules,
}: {
  meta: Meta;
  me: Me | null;
  busy: boolean;
  busyText: string;
  initialCode?: string;
  onCreateRoom: (seats: number) => void;
  onQuickPlay: (seats: number) => void;
  onJoin: (code: string) => void;
  onOpenRules: () => void;
}) {
  const [tab, setTab] = useState<Tab>('ai');
  const [seats, setSeats] = useState(4);
  const [code, setCode] = useState(initialCode.toUpperCase().slice(0, 4));
  const [formError, setFormError] = useState('');
  const [detail, setDetail] = useState<DetailCard>(null);

  useEffect(() => {
    if (initialCode) {
      setCode(initialCode.toUpperCase().slice(0, 4));
      if (initialCode.trim()) setTab('join');
    }
  }, [initialCode]);

  useEffect(() => {
    if (tab === 'join' && code.trim()) {
      setFormError('');
    }
  }, [tab, code]);

  const loginHref = `/login/?redirect=${encodeURIComponent(window.location.href)}`;
  const orderedCards = useMemo(
    () => ROLE_ORDER.map((type) => meta.cards.find((card) => card.type === type)).filter(Boolean) as CardMeta[],
    [meta],
  );
  const handSize = meta.handSizes[String(seats)] ?? 0;
  const total = meta.deckTotals[String(seats)] ?? 0;
  const target = meta.targets[String(seats)] ?? 0;
  const cover = assetUrl(meta.targetCard.image);
  const sideLeft = orderedCards.find((card) => card.type === 'ALIEN');
  const sideRight = orderedCards.find((card) => card.type === 'PRESIDENT');

  const submitJoin = () => {
    const normalized = code.trim().toUpperCase();
    if (!/^[A-Z0-9]{4}$/.test(normalized)) {
      setFormError('请输入 4 位房间号（字母或数字）');
      return;
    }
    setFormError('');
    onJoin(normalized);
  };

  return (
    <div className="landing">
      <div className="landing__aurora" aria-hidden="true">
        <i className="orb orb--one" />
        <i className="orb orb--two" />
        <i className="orb orb--three" />
        <span className="star star--one" />
        <span className="star star--two" />
        <span className="star star--three" />
        <span className="star star--four" />
      </div>

      <header className="landing-nav">
        <a className="landing-nav__brand" href="#top" aria-label="回到顶部">
          <Brand />
        </a>
        <nav className="landing-nav__links" aria-label="页面导航">
          <a className="landing-nav__hall" href="/games/">
            <span aria-hidden="true">←</span> 返回游戏大厅
          </a>
          <a href="#table">入席</a>
          <a href="#codex">身份档案</a>
          <button type="button" onClick={onOpenRules}>规则</button>
        </nav>
        <div className="landing-nav__account">
          {me ? (
            <>
              <Avatar seat={0} name={me.username} size="sm" />
              <span className="landing-nav__username">{me.username}</span>
            </>
          ) : (
            <a className="btn btn--ghost btn--small" href={loginHref}>
              <Icon name="lock" size={14} /> 登录入席
            </a>
          )}
        </div>
      </header>

      <main id="top">
        <section className="hero">
          <div className="hero__copy">
            <div className="hero__eyebrow">
              <span className="hero__line" />
              <span>3—6 人 · 学院身份推理 · 秘密传递</span>
            </div>
            <h1 className="hero__title">
              <span>冰冷的她</span>
              <span>在醒来之前</span>
            </h1>
            <div className="hero__subtitle">{GAME_EN_TITLE}</div>
            <p className="hero__lead">
              钟声之后，学院深处沉睡一位不愿醒来的少女。每个人手里都握着秘密的身份牌，而真相，藏在你亲手放下的每一张牌里。
            </p>
            <div className="hero__actions">
              <a className="btn btn--gold btn--large" href="#table">
                进入牌桌 <Icon name="arrow" size={18} />
              </a>
              <button type="button" className="btn btn--ghost btn--large" onClick={onOpenRules}>
                <Icon name="book" size={17} /> 阅读规则
              </button>
            </div>
            <div className="hero__stats">
              <div><strong>3—6</strong><span>人入席</span></div>
              <i />
              <div><strong>14</strong><span>种身份与目标</span></div>
              <i />
              <div><strong>0</strong><span>注册即开</span></div>
            </div>
          </div>

          <div className="hero__art" aria-label="冰冷的她在醒来之前卡牌视觉">
            <div className="hero__halo" />
            {sideLeft && (
              <div className="hero__side hero__side--left">
                <CardImage name={sideLeft.name} image={sideLeft.image} alt="" />
              </div>
            )}
            {sideRight && (
              <div className="hero__side hero__side--right">
                <CardImage name={sideRight.name} image={sideRight.image} alt="" />
              </div>
            )}
            <div className="hero__cover">
              <img src={cover} alt="冰冷的她在醒来之前封面卡牌" draggable={false} />
              <span className="hero__cover-glint" aria-hidden="true" />
            </div>
            <span className="hero__spark hero__spark--a">✦</span>
            <span className="hero__spark hero__spark--b">✧</span>
            <span className="hero__spark hero__spark--c">✦</span>
            <div className="hero__caption">
              <span className="hero__caption-dot" />
              今夜沉睡之人 · 遗体少女
            </div>
          </div>
        </section>

        <section className="premise" id="about">
          <div className="premise__item">
            <span className="premise__no">01</span>
            <div>
              <h3>藏好你的身份</h3>
              <p>最后一张手牌将成为最终身份牌，在此以前，每一张都可能是谎言。</p>
            </div>
          </div>
          <div className="premise__item">
            <span className="premise__no">02</span>
            <div>
              <h3>埋下防腐区的赌注</h3>
              <p>正面使用技能，或背面押入防腐区与疑惑区。MP 总和决定她能否安眠。</p>
            </div>
          </div>
          <div className="premise__item">
            <span className="premise__no">03</span>
            <div>
              <h3>五级优先级定胜负</h3>
              <p>外星人、感染者、犯人、学院派、归家部——不到揭晓，没人知道赢家。</p>
            </div>
          </div>
        </section>

        <section className="entry-section" id="table">
          <div className="entry-section__intro">
            <div className="eyebrow">TAKE A SEAT</div>
            <h2>今夜，<br />谁来守住她的秘密？</h2>
            <p>
              三种入席方式：独自推演、与旧友联机，或让 AI 补上空位。
              无需注册账号，登录寒栖学园通行证即可入座。
            </p>
            <ul className="entry-features">
              <li><span><Icon name="check" size={13} strokeWidth={2.2} /></span> 实时自动裁决，无需主持人</li>
              <li><span><Icon name="check" size={13} strokeWidth={2.2} /></span> 手机与桌面浏览器皆可游玩</li>
              <li><span><Icon name="check" size={13} strokeWidth={2.2} /></span> 房间内可随时补入 AI 陪练</li>
            </ul>
            <div className="entry-section__quote">
              “不要相信任何人手里的最后一张牌——”<span>甚至包括你自己。</span>
            </div>
          </div>

          <div className="entry-card">
            <div className="entry-tabs" role="tablist" aria-label="入席方式">
              {([
                { id: 'ai', label: '与 AI 推演', icon: 'spark' },
                { id: 'create', label: '创建房间', icon: 'crown' },
                { id: 'join', label: '加入房间', icon: 'users' },
              ] as const).map((item) => (
                <button
                  key={item.id}
                  type="button"
                  role="tab"
                  aria-selected={tab === item.id}
                  className={`entry-tab ${tab === item.id ? 'is-active' : ''}`}
                  onClick={() => { setTab(item.id); setFormError(''); }}
                >
                  <Icon name={item.icon} size={15} /> {item.label}
                </button>
              ))}
            </div>

            <div className="entry-card__body">
              {!me && (
                <div className="login-banner">
                  <span><Icon name="lock" size={16} /></span>
                  <div>
                    <strong>入席前请先登录寒栖学园通行证</strong>
                    <p>登录后席位会与账号绑定，刷新或断线都能回到同一张牌桌。</p>
                  </div>
                  <a className="btn btn--ghost btn--small" href={loginHref}>前往登录</a>
                </div>
              )}

              {tab !== 'join' && (
                <>
                  <div className="field-label">选择入席人数</div>
                  <div className="seat-picker">
                    {[3, 4, 5, 6].map((count) => (
                      <button
                        key={count}
                        type="button"
                        className={`seat-option ${seats === count ? 'is-selected' : ''}`}
                        onClick={() => setSeats(count)}
                        aria-pressed={seats === count}
                      >
                        <strong>{count} 人</strong>
                        <span>{SEAT_LABELS[count]}</span>
                      </button>
                    ))}
                  </div>
                  <div className="seat-summary">
                    <span><Icon name="users" size={14} /> {seats} 人入席</span>
                    <i />
                    <span>每人 {handSize} 张牌</span>
                    <i />
                    <span>共 {total} 张</span>
                    <i />
                    <span>防腐目标 {target}</span>
                  </div>
                </>
              )}

              {tab === 'ai' && (
                <p className="entry-desc">
                  独自入席，其余席位由 AI 坐满。每一局身份随机、视角独立，AI 会摸牌、藏牌、质疑，也会在【秀才】询问时做出自己的选择。
                </p>
              )}
              {tab === 'create' && (
                <p className="entry-desc">
                  创建一间私密牌桌，把房间号或邀请链接发给旧友。入夜之前，你可以随时把空席交给 AI，或补满 AI 直接开局。
                </p>
              )}

              {tab === 'join' && (
                <>
                  <div className="field-label">输入 4 位房间号</div>
                  <input
                    className="room-code-input"
                    value={code}
                    onChange={(event) => setCode(event.target.value.replace(/[^a-zA-Z0-9]/g, '').toUpperCase().slice(0, 4))}
                    onKeyDown={(event) => { if (event.key === 'Enter' && me && !busy) submitJoin(); }}
                    placeholder="例如 7K2M"
                    autoCapitalize="characters"
                    autoComplete="off"
                    spellCheck={false}
                    maxLength={4}
                    aria-label="4 位房间号"
                  />
                  <p className="entry-desc entry-desc--tight">
                    输入旧友发来的房间号即可入席；被邀请链接带来时，房间号会自动填好。
                  </p>
                </>
              )}

              {formError && <div className="form-error">{formError}</div>}

              {tab === 'ai' && (
                <button
                  type="button"
                  className="btn btn--gold btn--block btn--large"
                  disabled={!me || busy}
                  onClick={() => onQuickPlay(seats)}
                >
                  {busy ? <LoadingDots label={busyText || '正在布置牌桌'} /> : <>与 AI 入席 <Icon name="arrow" size={18} /></>}
                </button>
              )}
              {tab === 'create' && (
                <button
                  type="button"
                  className="btn btn--gold btn--block btn--large"
                  disabled={!me || busy}
                  onClick={() => onCreateRoom(seats)}
                >
                  {busy ? <LoadingDots label={busyText || '正在布置牌桌'} /> : <>创建房间，邀请好友 <Icon name="arrow" size={18} /></>}
                </button>
              )}
              {tab === 'join' && (
                <button
                  type="button"
                  className="btn btn--gold btn--block btn--large"
                  disabled={!me || busy || code.trim().length !== 4}
                  onClick={submitJoin}
                >
                  {busy ? <LoadingDots label={busyText || '正在叩响牌桌'} /> : <>加入牌桌 <Icon name="arrow" size={18} /></>}
                </button>
              )}

              <div className="entry-card__foot">
                <Icon name="shield" size={13} />
                牌局只在你的浏览器与服务器之间传递所需信息，其他玩家看不到你的手牌与私密线索。
              </div>
            </div>
          </div>
        </section>

        <section className="codex" id="codex">
          <div className="codex__head">
            <div>
              <div className="eyebrow">THE FOURTEEN</div>
              <h2>十四张牌，十四种活下来的方式</h2>
            </div>
            <button type="button" className="btn btn--ghost btn--small" onClick={onOpenRules}>
              <Icon name="book" size={14} /> 查看完整规则
            </button>
          </div>

          <div className="codex-grid">
            {orderedCards.map((card, index) => (
              <button
                type="button"
                className="codex-card"
                key={card.type}
                style={{ animationDelay: `${Math.min(index, 12) * 35}ms` }}
                onClick={() => setDetail(card)}
              >
                <span className="codex-card__art">
                  <CardImage name={card.name} image={card.image} alt={`${card.name}身份牌`} />
                  <span className="codex-card__shine" aria-hidden="true" />
                </span>
                <span className="codex-card__info">
                  <strong>{card.name}</strong>
                  <MetaLine card={card} />
                  <em>{card.winCondition}</em>
                </span>
              </button>
            ))}
            <button
              type="button"
              className="codex-card codex-card--target"
              onClick={() => setDetail({
                type: 'TARGET',
                name: meta.targetCard.name,
                image: meta.targetCard.image,
                note: meta.targetCard.note,
                mp: 0,
                priority: 0,
                copies: 0,
                skill: '',
                winCondition: '',
              })}
            >
              <span className="codex-card__art">
                <CardImage name={meta.targetCard.name} image={meta.targetCard.image} alt="遗体少女目标牌" />
                <span className="codex-card__shine" aria-hidden="true" />
              </span>
              <span className="codex-card__info">
                <strong>{meta.targetCard.name}</strong>
                <span className="meta-line"><span>中央目标牌</span><i /><span>非身份</span></span>
                <em>防腐区 MP 总和达到本局目标值即处理成功。</em>
              </span>
            </button>
          </div>
        </section>

        <section className="landing-quote">
          <span className="landing-quote__star">✦</span>
          <blockquote>
            「不要相信任何人手里的最后一张牌，<br className="desktop-only" />包括你自己。」
          </blockquote>
          <cite>—— 寒栖学园 · 夜间守则</cite>
        </section>
      </main>

      <footer className="landing-footer">
        <Brand compact />
        <span>© 寒栖学园 · 同人推理桌游</span>
      </footer>

      <CardDetailModal card={detail} onClose={() => setDetail(null)} />
    </div>
  );
}
