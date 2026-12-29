import type { ReactNode } from 'react';

export type IconName =
  | 'arrow-left'
  | 'arrow-right'
  | 'clock'
  | 'check'
  | 'chevron-left'
  | 'chevron-right'
  | 'copy'
  | 'crown'
  | 'eye'
  | 'history'
  | 'key'
  | 'logout'
  | 'mic'
  | 'mic-off'
  | 'scroll'
  | 'shield'
  | 'sparkle'
  | 'sword'
  | 'users'
  | 'volume'
  | 'x';

const ICONS: Record<IconName, ReactNode> = {
  'arrow-left': (
    <>
      <path d="M19 12H5" />
      <path d="m11 18-6-6 6-6" />
    </>
  ),
  'arrow-right': (
    <>
      <path d="M5 12h14" />
      <path d="m13 6 6 6-6 6" />
    </>
  ),
  clock: (
    <>
      <circle cx="12" cy="12" r="8.5" />
      <path d="M12 7.5V12l3 2" />
    </>
  ),
  check: <path d="m5 12.5 4.5 4.5L19 7" />,
  'chevron-left': <path d="m14.5 6-6 6 6 6" />,
  'chevron-right': <path d="m9.5 6 6 6-6 6" />,
  copy: (
    <>
      <rect x="8.5" y="8.5" width="11" height="11" rx="2" />
      <path d="M15.5 8.5V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v7.5a2 2 0 0 0 2 2h2.5" />
    </>
  ),
  crown: (
    <>
      <path d="m4 8 4.3 4L12 5l3.7 7L20 8l-1.6 10.5H5.6L4 8Z" />
      <path d="M5.5 18.5h13" />
    </>
  ),
  eye: (
    <>
      <path d="M2.8 12s3.4-6.2 9.2-6.2S21.2 12 21.2 12s-3.4 6.2-9.2 6.2S2.8 12 2.8 12Z" />
      <circle cx="12" cy="12" r="2.8" />
    </>
  ),
  history: (
    <>
      <path d="M4 12a8 8 0 1 0 2.3-5.6L4 8.7" />
      <path d="M4 4.5v4.2h4.2" />
      <path d="M12 8v4.3l3 1.8" />
    </>
  ),
  key: (
    <>
      <circle cx="8" cy="15" r="4" />
      <path d="m11 12 8-8" />
      <path d="m15 8 2.5 2.5" />
      <path d="m18 5 2 2" />
    </>
  ),
  logout: (
    <>
      <path d="M10 5H6a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h4" />
      <path d="M14 8.5 17.5 12 14 15.5" />
      <path d="M17 12H9" />
    </>
  ),
  mic: (
    <>
      <rect x="9" y="3.5" width="6" height="11" rx="3" />
      <path d="M5.5 11.5a6.5 6.5 0 0 0 13 0" />
      <path d="M12 18v3" />
      <path d="M8.5 21h7" />
    </>
  ),
  'mic-off': (
    <>
      <path d="M9 6.5a3 3 0 0 1 6 0V12" />
      <path d="M15 15.5a4.8 4.8 0 0 1-8.5-2V10" />
      <path d="M5.5 11.5a6.5 6.5 0 0 0 10.8 5" />
      <path d="M12 18v3" />
      <path d="M8.5 21h7" />
      <path d="m4 4 16 16" />
    </>
  ),
  scroll: (
    <>
      <path d="M6 4h10a2 2 0 0 1 2 2v13a2 2 0 0 0 2 2H8a2 2 0 0 1-2-2V4Z" />
      <path d="M6 19a2 2 0 0 1 2-2h12" />
      <path d="M9.5 8h5.5M9.5 11.5h5.5" />
    </>
  ),
  shield: (
    <>
      <path d="M12 3.2 19 6v5.2c0 4.2-2.7 7.6-7 9.6-4.3-2-7-5.4-7-9.6V6l7-2.8Z" />
      <path d="m9 12 2.1 2.1L15.3 10" />
    </>
  ),
  sparkle: (
    <>
      <path d="M12 3.5c.5 4.5 2.9 7.2 7.6 8.5-4.7 1.3-7.1 4-7.6 8.5-.5-4.5-2.9-7.2-7.6-8.5 4.7-1.3 7.1-4 7.6-8.5Z" />
      <path d="M19 3v3M17.5 4.5h3" />
    </>
  ),
  sword: (
    <>
      <path d="M20.5 3.5 9.2 14.8" />
      <path d="m20.5 3.5-1 4.5-2 2-1.2-1.2" />
      <path d="M7.2 11.2 5 13.4l5.6 5.6 2.2-2.2" />
      <path d="m8.3 15.7-4 4" />
      <path d="m6.5 18.3 2.2 2.2" />
    </>
  ),
  users: (
    <>
      <circle cx="9" cy="8.5" r="3.2" />
      <path d="M3.5 19c.3-3.3 2.2-5.2 5.5-5.2s5.2 1.9 5.5 5.2" />
      <path d="M16 5.8a3 3 0 0 1 0 5.9" />
      <path d="M17.5 14.2c1.8.7 2.8 2.3 3 4.8" />
    </>
  ),
  volume: (
    <>
      <path d="M4 9.5v5h3.5L12 18V6L7.5 9.5H4Z" />
      <path d="M15.5 9a4.2 4.2 0 0 1 0 6" />
      <path d="M18 6.5a7.6 7.6 0 0 1 0 11" />
    </>
  ),
  x: (
    <>
      <path d="m6 6 12 12" />
      <path d="m18 6-12 12" />
    </>
  ),
};

interface IconProps {
  name: IconName;
  size?: number;
  className?: string;
}

export function Icon({ name, size = 18, className = '' }: IconProps) {
  return (
    <svg
      className={`av-icon ${className}`}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      {ICONS[name]}
    </svg>
  );
}

/** 阿瓦隆徽记：圆环与剑，不依赖外部图片。 */
export function Crest({ className = '' }: { className?: string }) {
  return (
    <svg
      className={`av-crest ${className}`}
      viewBox="0 0 64 64"
      fill="none"
      aria-hidden="true"
      focusable="false"
    >
      <circle cx="32" cy="32" r="29" stroke="currentColor" strokeOpacity=".42" strokeWidth="1" />
      <circle
        cx="32"
        cy="32"
        r="24.5"
        stroke="currentColor"
        strokeOpacity=".2"
        strokeWidth=".8"
        strokeDasharray="1 4"
      />
      <path
        d="M32 8.5 36 19v18.5L32 43l-4-5.5V19l4-10.5Z"
        fill="currentColor"
        fillOpacity=".12"
        stroke="currentColor"
        strokeWidth="1.3"
        strokeLinejoin="round"
      />
      <path d="M32 14v27" stroke="currentColor" strokeWidth=".9" strokeOpacity=".7" />
      <path
        d="M20 27.5c7.8 4.3 16.2 4.3 24 0"
        stroke="currentColor"
        strokeWidth="1.4"
        strokeLinecap="round"
      />
      <path d="M32 35v14" stroke="currentColor" strokeWidth="1.4" strokeLinecap="round" />
      <circle cx="32" cy="51.5" r="2" fill="currentColor" />
      <circle cx="51.5" cy="16" r="1.15" fill="currentColor" fillOpacity=".75" />
      <circle cx="12.5" cy="44" r=".95" fill="currentColor" fillOpacity=".6" />
      <path d="M46 44.5h4M48 42.5v4" stroke="currentColor" strokeOpacity=".45" strokeWidth=".8" />
    </svg>
  );
}

export function Brand({ slim = false }: { slim?: boolean }) {
  return (
    <div className={`av-brand${slim ? ' is-slim' : ''}`}>
      <span className="av-brand-mark">
        <Crest />
      </span>
      <span className="av-brand-copy">
        <span className="av-brand-word">AVALON</span>
        {!slim && <span className="av-brand-sub">阿瓦隆 · 圆桌之约</span>}
      </span>
    </div>
  );
}

export function AmbientBackdrop({ variant = 'lake' }: { variant?: 'lake' | 'hall' | 'table' }) {
  return <div className={`av-ambient av-ambient-${variant}`} aria-hidden="true" />;
}

interface TopBarProps {
  backHref: string;
  backLabel: string;
  userName?: string;
  onHistory?: () => void;
  historyActive?: boolean;
  onLogout?: () => void;
}

export function TopBar({
  backHref,
  backLabel,
  userName,
  onHistory,
  historyActive = false,
  onLogout,
}: TopBarProps) {
  return (
    <header className="av-topbar av-wrap">
      <Brand />
      <div className="av-topbar-actions">
        <a href={backHref} className="av-chip">
          <Icon name="arrow-left" size={15} />
          <span>{backLabel}</span>
        </a>
        {onHistory && (
          <button
            type="button"
            className={`av-chip${historyActive ? ' is-active' : ''}`}
            onClick={onHistory}
          >
            <Icon name="history" size={15} />
            <span>对局历史</span>
          </button>
        )}
        {userName && (
          <div className="av-user" title={`已登录：${userName}`}>
            <span className="av-user-avatar">{Array.from(userName)[0]?.toUpperCase()}</span>
            <span className="av-user-name">{userName}</span>
          </div>
        )}
        {onLogout && (
          <button
            type="button"
            className="av-icon-btn"
            onClick={onLogout}
            aria-label="退出登录"
            title="退出登录"
          >
            <Icon name="logout" size={16} />
          </button>
        )}
      </div>
    </header>
  );
}
