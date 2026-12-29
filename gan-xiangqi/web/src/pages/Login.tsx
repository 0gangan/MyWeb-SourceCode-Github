import { useEffect } from 'react';

/**
 * 旧登录地址只作为跳板：账号登录统一到门户的账号中心完成。
 * 中国象棋不再维护自己的登录/注册表单。
 */
export default function Login() {
  useEffect(() => {
    const raw = new URLSearchParams(window.location.search).get('next');
    const valid = raw && raw.startsWith('/') && !raw.startsWith('//') && raw !== '/login';
    const next = valid ? raw : '/xiangqi/lobby';
    const mode = window.location.pathname.endsWith('/register') ? '&mode=register' : '';
    window.location.replace('/account/?next=' + encodeURIComponent(next) + mode);
  }, []);

  return (
    <div className="xq-shell">
      <div className="xq-state-card">
        <p>正在前往统一账号中心…</p>
      </div>
    </div>
  );
}
