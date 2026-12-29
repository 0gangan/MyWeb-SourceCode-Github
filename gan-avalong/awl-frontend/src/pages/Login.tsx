import { useEffect } from 'react';
import { AmbientBackdrop, Crest } from '../components/Ui';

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
    <div className="av-page av-gate">
      <AmbientBackdrop variant="lake" />
      <div className="av-gate-inner">
        <span className="av-gate-crest">
          <Crest />
        </span>
        <span className="av-gate-word">AVALON</span>
        <p>正在前往统一账号中心</p>
        <small>星辰将引领你回到圆桌</small>
        <span className="av-spinner" aria-hidden="true" />
      </div>
    </div>
  );
}
