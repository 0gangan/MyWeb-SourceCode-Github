import type { CSSProperties } from 'react';

const ICONS: Record<string, JSX.Element> = {
  snow: (
    <>
      <path d="M12 2v20M3.5 6.8l17 10.4M20.5 6.8l-17 10.4" />
      <path d="M12 5.2 9.8 3.4M12 5.2l2.2-1.8M12 18.8l-2.2 1.8M12 18.8l2.2 1.8M5.2 9.1l-2.7-.3M6 13.4l-2.3 1.6M18.8 14.9l2.7.3M18 10.6l2.3-1.6" />
    </>
  ),
  arrow: <path d="M5 12h14M13 6l6 6-6 6" />,
  book: (
    <>
      <path d="M12 6.5C10.4 5.1 8.3 4.6 5 5v13c3.3-.4 5.4.1 7 1.5 1.6-1.4 3.7-1.9 7-1.5V5c-3.3-.4-5.4.1-7 1.5Z" />
      <path d="M12 6.5v13" />
    </>
  ),
  users: (
    <>
      <circle cx="9" cy="8" r="3.2" />
      <path d="M3 20c.4-3.6 2.5-5.5 6-5.5s5.6 1.9 6 5.5" />
      <path d="M16 5.2a3 3 0 0 1 0 5.8M17.4 14.8c2.1.7 3.3 2.4 3.6 5.2" />
    </>
  ),
  copy: (
    <>
      <rect x="8" y="8" width="11" height="12" rx="2" />
      <path d="M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h2" />
    </>
  ),
  link: (
    <>
      <path d="M10 14a4.5 4.5 0 0 0 6.4.5l2.6-2.6a4.5 4.5 0 0 0-6.4-6.4L11.4 6.7" />
      <path d="M14 10a4.5 4.5 0 0 0-6.4-.5L5 12.1a4.5 4.5 0 0 0 6.4 6.4l1.2-1.2" />
    </>
  ),
  check: <path d="m4.5 12.5 5 5L20 6.5" />,
  crown: <path d="M3 8.5 8 12l4-7 4 7 5-3.5-2 10H5l-2-10Z" />,
  robot: (
    <>
      <rect x="4" y="8" width="16" height="11" rx="3" />
      <path d="M12 4v4M9 13h.01M15 13h.01M9.5 16.2h5" />
      <circle cx="12" cy="3.4" r="1.2" />
    </>
  ),
  exit: (
    <>
      <path d="M10 4H5v16h5M15 8l4 4-4 4M19 12H9" />
    </>
  ),
  close: <path d="M5 5l14 14M19 5 5 19" />,
  refresh: (
    <>
      <path d="M4 11a8 8 0 0 1 13.7-5.2L20 8M20 4v4h-4M20 13a8 8 0 0 1-13.7 5.2L4 16M4 20v-4h4" />
    </>
  ),
  lock: (
    <>
      <rect x="5" y="10" width="14" height="10" rx="2.5" />
      <path d="M8 10V7a4 4 0 0 1 8 0v3M12 14v2.5" />
    </>
  ),
  eye: (
    <>
      <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z" />
      <circle cx="12" cy="12" r="2.8" />
    </>
  ),
  eyeoff: (
    <>
      <path d="M3 3l18 18M10.6 6.1c.5-.1.9-.1 1.4-.1 6 0 9.5 6 9.5 6a16 16 0 0 1-3 3.8M6.3 7.3A16.6 16.6 0 0 0 2.5 12s3.5 6 9.5 6c1.6 0 3.1-.4 4.4-1" />
    </>
  ),
  spark: <path d="M12 2.5c.5 5.7 3.8 9 9.5 9.5-5.7.5-9 3.8-9.5 9.5-.5-5.7-3.8-9-9.5-9.5 5.7-.5 9-3.8 9.5-9.5Z" />,
  moon: <path d="M20 14.7A8.5 8.5 0 0 1 9.3 4 8.5 8.5 0 1 0 20 14.7Z" />,
  plus: <path d="M12 5v14M5 12h14" />,
  trash: (
    <>
      <path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5" />
    </>
  ),
  info: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 11v6M12 7.5h.01" />
    </>
  ),
  shield: <path d="M12 3 5 6v6c0 4.4 2.9 7.7 7 9 4.1-1.3 7-4.6 7-9V6l-7-3Z" />,
  send: <path d="m21 3-7 18-4-7-7-4 18-7ZM10 14 21 3" />,
  logout: (
    <>
      <path d="M15 4h4v16h-4M11 8l-4 4 4 4M7 12h10" />
    </>
  ),
  chat: <path d="M4 5h16v11H9l-5 4V5Z" />,
  help: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M9.5 9a2.6 2.6 0 1 1 4.1 2.1c-1 .7-1.6 1.2-1.6 2.4M12 16.8h.01" />
    </>
  ),
};

export function Icon({
  name,
  size = 18,
  strokeWidth = 1.6,
  className = '',
  style,
}: {
  name: keyof typeof ICONS | string;
  size?: number;
  strokeWidth?: number;
  className?: string;
  style?: CSSProperties;
}) {
  return (
    <svg
      className={`icon ${className}`}
      style={style}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={strokeWidth}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {ICONS[name] ?? ICONS.spark}
    </svg>
  );
}
