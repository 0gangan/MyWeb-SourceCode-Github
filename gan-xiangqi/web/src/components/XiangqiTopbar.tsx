import { useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth';

interface XiangqiTopbarProps {
  backLabel: string;
  backTo?: string;
  externalBack?: boolean;
  onBack?: () => void;
}

export default function XiangqiTopbar({
  backLabel,
  backTo = '/lobby',
  externalBack = false,
  onBack,
}: XiangqiTopbarProps) {
  const navigate = useNavigate();
  const { user, logout } = useAuth();

  useEffect(() => {
    const previous = document.title;
    document.title = '中国象棋 · Gan 游戏';
    return () => {
      document.title = previous;
    };
  }, []);

  const backContent = (
    <>
      <span aria-hidden="true">←</span>
      {backLabel}
    </>
  );

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <header className="xq-topbar">
      {onBack ? (
        <button type="button" className="xq-back" onClick={onBack}>
          {backContent}
        </button>
      ) : externalBack ? (
        <a className="xq-back" href={backTo}>
          {backContent}
        </a>
      ) : (
        <Link className="xq-back" to={backTo}>
          {backContent}
        </Link>
      )}

      {user && (
        <div className="xq-user-chip" title={`已通过 sys 登录：${user.username}`}>
          <span className="xq-user-avatar" aria-hidden="true">
            {user.username.slice(0, 1).toUpperCase()}
          </span>
          <span className="xq-user-name">{user.username}</span>
          <span className="xq-user-divider" aria-hidden="true" />
          <button type="button" className="xq-logout" onClick={handleLogout}>
            退出
          </button>
        </div>
      )}
    </header>
  );
}
