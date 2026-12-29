import type { CardInstance, CardMeta, IdentityReveal, PlayerView } from '../types';
import { assetUrl } from '../api';
import { Icon } from './Icons';

const AVATAR_TONES = ['amber', 'rose', 'jade', 'indigo', 'plum', 'slate'];
export const GAME_EN_TITLE = 'EMBALMING GIRL';

export function Brand({ compact = false, subtitle }: { compact?: boolean; subtitle?: string }) {
  return (
    <div className={`brand ${compact ? 'brand--compact' : ''}`}>
      <span className="brand__mark">
        <Icon name="snow" size={compact ? 18 : 22} strokeWidth={1.35} />
      </span>
      <span className="brand__copy">
        <span className="brand__title">冰冷的她在醒来之前</span>
        <span className="brand__sub">{subtitle ?? GAME_EN_TITLE}</span>
      </span>
    </div>
  );
}

export function Avatar({
  seat,
  name,
  size = 'md',
}: {
  seat: number;
  name: string;
  size?: 'sm' | 'md' | 'lg';
}) {
  const tone = AVATAR_TONES[seat % AVATAR_TONES.length];
  return (
    <span className={`avatar avatar--${size} avatar--${tone}`} aria-hidden="true">
      {Array.from(name.trim())[0] || '席'}
    </span>
  );
}

export function CardImage({
  name,
  image,
  alt,
  className = '',
}: {
  name: string;
  image?: string;
  alt?: string;
  className?: string;
}) {
  if (!image) {
    return (
      <div className={`card-fallback ${className}`}>
        <Icon name="snow" size={22} />
        <span>{name}</span>
      </div>
    );
  }
  return (
    <img
      className={className}
      src={assetUrl(image)}
      alt={alt ?? `${name}卡牌`}
      loading="lazy"
      draggable={false}
    />
  );
}

export function HandCard({
  card,
  index,
  active,
  disabled,
  onClick,
}: {
  card: CardInstance;
  index: number;
  active: boolean;
  disabled: boolean;
  onClick?: () => void;
}) {
  return (
    <button
      type="button"
      className={`hand-card ${active ? 'is-active' : ''}`}
      onClick={onClick}
      disabled={disabled}
      style={{ animationDelay: `${Math.min(index, 8) * 55}ms` }}
      aria-label={`手牌 ${card.name}，${active ? '点击选择行动' : '当前不可行动'}`}
      data-card-type={card.type}
    >
      <span className="hand-card__frame">
        <CardImage name={card.name} image={card.image} alt={`${card.name}身份牌`} />
        {card.type === 'CULPRIT' && <span className="hand-card__flag">不可主动正面打出</span>}
      </span>
      <span className="hand-card__caption">
        <strong>{card.name}</strong>
        <em>{card.mp >= 0 ? `MP ${card.mp}` : `MP ${card.mp}`}</em>
      </span>
    </button>
  );
}

export function MiniCard({
  card,
  muted = false,
  onClick,
}: {
  card: CardInstance;
  muted?: boolean;
  onClick?: () => void;
}) {
  const content = (
    <>
      <CardImage name={card.name} image={card.image} alt={`${card.name}（正面）`} />
      <span>{card.name}</span>
    </>
  );
  if (onClick) {
    return (
      <button type="button" className={`mini-card ${muted ? 'is-muted' : ''}`} onClick={onClick} title={card.name}>
        {content}
      </button>
    );
  }
  return (
    <span className={`mini-card ${muted ? 'is-muted' : ''}`} title={card.name}>
      {content}
    </span>
  );
}

export function CardBack({ index, small = false, tilt = 0 }: { index?: number; small?: boolean; tilt?: number }) {
  return (
    <span
      className={`card-back ${small ? 'card-back--small' : ''} ${tilt ? 'card-back--tilted' : ''}`}
      style={tilt ? { transform: `rotate(${tilt}deg)` } : undefined}
      aria-hidden="true"
    >
      <span className="card-back__inner">
        <Icon name="snow" size={small ? 14 : 24} strokeWidth={1.25} />
      </span>
      {typeof index === 'number' && <span className="card-back__no">{index + 1}</span>}
    </span>
  );
}

export function LockBadge() {
  return (
    <span className="status-chip status-chip--lock">
      <Icon name="lock" size={11} /> 已锁定
    </span>
  );
}

export function PlayerBadge({ player }: { player: PlayerView }) {
  return (
    <>
      {player.isYou && <span className="status-chip status-chip--you">你</span>}
      {player.isHost && <span className="status-chip status-chip--host">房主</span>}
      {player.isBot && (
        <span className="status-chip status-chip--ai">
          <Icon name="robot" size={11} /> AI
        </span>
      )}
    </>
  );
}

export function MetaLine({ card }: { card: CardMeta | CardInstance | IdentityReveal }) {
  return (
    <span className="meta-line">
      <span>{card.mp >= 0 ? `MP ${card.mp}` : `MP ${card.mp}`}</span>
      <i />
      <span>优先级 {card.priority}</span>
    </span>
  );
}

export function LoadingDots({ label = '正在整理牌局' }: { label?: string }) {
  return (
    <span className="loading-dots" role="status">
      <span>{label}</span>
      <span className="dots" aria-hidden="true">
        <i />
        <i />
        <i />
      </span>
    </span>
  );
}
