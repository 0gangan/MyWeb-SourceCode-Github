import { useEffect } from 'react';

/**
 * 旧登录地址只负责把用户送到门户的统一账号中心。
 * 阿瓦隆不再有自己的登录/注册表单；账号由独立的 sys 服务负责。
 */
export default function Login() {
  useEffect(() => {
    const raw = new URLSearchParams(window.location.search).get('next');
    const valid = raw && raw.startsWith('/') && !raw.startsWith('//') && raw !== '/login';
    const next = valid ? raw : '/avalon/lobby';
    const mode = window.location.pathname.endsWith('/register') ? '&mode=register' : '';
    window.location.replace('/account/?next=' + encodeURIComponent(next) + mode);
  }, []);

  return (
    <div className="flex min-h-screen items-center justify-center p-4">
      <p className="text-sm text-gray-500">正在前往统一账号中心…</p>
    </div>
  );
}
