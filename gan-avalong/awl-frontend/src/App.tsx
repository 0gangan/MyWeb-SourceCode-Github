import { useEffect } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import Login from './pages/Login';
import Lobby from './pages/Lobby';
import Room from './pages/Room';
import Game from './pages/Game';
import History from './pages/History';
import { useUserStore } from './store/useUserStore';
import { AmbientBackdrop, Crest } from './components/Ui';

function RequireAuth({ children }: { children: JSX.Element }) {
  const user = useUserStore((s) => s.user);
  const checked = useUserStore((s) => s.checked);
  const refresh = useUserStore((s) => s.refresh);

  useEffect(() => {
    if (!checked) {
      void refresh();
    }
  }, [checked, refresh]);

  if (!checked) {
    return (
      <div className="av-page av-gate">
        <AmbientBackdrop variant="lake" />
        <div className="av-gate-inner">
          <span className="av-gate-crest">
            <Crest />
          </span>
          <span className="av-gate-word">AVALON</span>
          <p>正在辨认你的圆桌席位</p>
          <span className="av-spinner" aria-hidden="true" />
        </div>
      </div>
    );
  }
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  return children;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Login />} />
      <Route path="/" element={<Navigate to="/lobby" replace />} />
      <Route
        path="/lobby"
        element={
          <RequireAuth>
            <Lobby />
          </RequireAuth>
        }
      />
      <Route
        path="/room/:roomCode"
        element={
          <RequireAuth>
            <Room />
          </RequireAuth>
        }
      />
      <Route
        path="/game/:gameId"
        element={
          <RequireAuth>
            <Game />
          </RequireAuth>
        }
      />
      <Route
        path="/history"
        element={
          <RequireAuth>
            <History />
          </RequireAuth>
        }
      />
    </Routes>
  );
}
