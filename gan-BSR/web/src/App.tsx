import { useCallback, useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { API_BASE, ApiError, BASE, api } from './api';
import type { Me, Meta, RoomView } from './types';
import { Landing } from './components/Landing';
import { Lobby } from './components/Lobby';
import { Game } from './components/Game';
import { RuleModal } from './components/RuleModal';
import { Brand, LoadingDots } from './components/Visuals';
import { Icon } from './components/Icons';

interface ToastState {
  id: number;
  kind: 'error' | 'success' | 'info';
  text: string;
}

function messageOf(error: unknown) {
  if (error instanceof ApiError) return error.message;
  if (error instanceof Error) return error.message;
  return '发生了什么，请再试一次';
}

export default function App() {
  const [meta, setMeta] = useState<Meta | null>(null);
  const [me, setMe] = useState<Me | null>(null);
  const [view, setView] = useState<RoomView | null>(null);
  const [bootError, setBootError] = useState('');
  const [booting, setBooting] = useState(true);
  const [bootNonce, setBootNonce] = useState(0);
  const [joiningCode, setJoiningCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [busyText, setBusyText] = useState('');
  const [rulesOpen, setRulesOpen] = useState(false);
  const [toast, setToast] = useState<ToastState | null>(null);

  const viewRef = useRef<RoomView | null>(null);
  viewRef.current = view;
  const pullRef = useRef<() => void>(() => undefined);

  const showToast = useCallback((kind: ToastState['kind'], text: string) => {
    setToast({ id: Date.now(), kind, text });
  }, []);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast((current) => (current?.id === toast.id ? null : current)), 4200);
    return () => window.clearTimeout(timer);
  }, [toast]);

  const applyView = useCallback((next: RoomView) => {
    setView((previous) => {
      if (previous && previous.code === next.code && next.version < previous.version) return previous;
      return next;
    });
  }, []);

  const enterRoom = useCallback((next: RoomView) => {
    applyView(next);
    setJoiningCode('');
    history.replaceState(null, '', `${BASE}?room=${encodeURIComponent(next.code)}`);
  }, [applyView]);

  const exitToLanding = useCallback((message?: string, kind: ToastState['kind'] = 'info') => {
    setView(null);
    setBusy(false);
    setBusyText('');
    history.replaceState(null, '', BASE);
    window.scrollTo(0, 0);
    if (message) setToast({ id: Date.now(), kind, text: message });
  }, []);

  // 启动：读取卡牌元数据、登录状态，并按 URL 中的房间号恢复牌桌。
  useEffect(() => {
    let cancelled = false;
    setBooting(true);
    setBootError('');
    const params = new URLSearchParams(window.location.search);
    const roomCode = params.get('room')?.trim().toUpperCase() || '';
    const joinCode = params.get('join')?.trim().toUpperCase() || '';
    if (joinCode) setJoiningCode(joinCode);

    (async () => {
      try {
        const [metaData, meData] = await Promise.all([api.meta(), api.me()]);
        if (cancelled) return;
        setMeta(metaData);
        setMe(meData);
        if (roomCode) {
          if (meData) {
            try {
              const room = await api.room(roomCode);
              if (cancelled) return;
              enterRoom(room);
            } catch (error) {
              if (cancelled) return;
              history.replaceState(null, '', BASE);
              if (error instanceof ApiError && error.code === 401) {
                showToast('info', '请先登录，再打开邀请链接入席');
              } else {
                showToast('error', error instanceof ApiError && (error.code === 404 || error.code === 403)
                  ? '这间牌桌已经散席或不存在'
                  : messageOf(error));
              }
            }
          } else {
            showToast('info', '请先登录，再打开邀请链接入席');
          }
        }
      } catch (error) {
        if (!cancelled) setBootError(messageOf(error));
      } finally {
        if (!cancelled) setBooting(false);
      }
    })();
    return () => { cancelled = true; };
  }, [bootNonce, enterRoom, showToast]);

  // 轮询兜底：WebSocket 负责即时刷新，轮询保证断线、休眠或反代断开时仍能继续。
  useEffect(() => {
    const code = view?.code;
    if (!code) return;
    let cancelled = false;
    let inFlight = false;
    const pull = async () => {
      if (inFlight) return;
      inFlight = true;
      try {
        const next = await api.room(code);
        if (!cancelled) applyView(next);
      } catch (error) {
        if (!cancelled && viewRef.current?.code === code && error instanceof ApiError && [401, 403, 404].includes(error.code)) {
          exitToLanding(error.code === 401 ? '登录状态已失效，请重新登录后入席' : '这间牌桌已经散席或不存在', 'error');
        }
      } finally {
        inFlight = false;
      }
    };
    pullRef.current = () => { void pull(); };
    void pull();
    const timer = window.setInterval(() => { void pull(); }, 1400);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
      pullRef.current = () => undefined;
    };
  }, [view?.code, applyView, exitToLanding]);

  // STOMP over WebSocket：只接收「房间已变化」提示，随后拉取一份按当前用户过滤的新视图。
  useEffect(() => {
    const code = view?.code;
    if (!code) return;
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const client = new Client({
      brokerURL: `${protocol}//${window.location.host}${BASE}ws`,
      reconnectDelay: 2600,
      heartbeatIncoming: 12000,
      heartbeatOutgoing: 12000,
      debug: () => undefined,
      onConnect: () => {
        client.subscribe(`/topic/coldher/${code}`, (frame) => {
          try {
            const message = JSON.parse(frame.body) as { type?: string; code?: string };
            if (message.type === 'ROOM_UPDATED' && message.code === code) pullRef.current();
          } catch {
            // 无法解析的广播被忽略，轮询仍会刷新状态。
          }
        });
      },
    });
    client.activate();
    return () => { void client.deactivate(); };
  }, [view?.code]);

  // 房间或阶段切换时回到顶部，避免在手机端保留大厅滚动位置而遮住第一排玩家。
  useEffect(() => {
    window.scrollTo(0, 0);
  }, [view?.code, view?.status]);

  const runBusy = useCallback(async (label: string, task: () => Promise<void>) => {
    if (busy) return;
    setBusy(true);
    setBusyText(label);
    try {
      await task();
    } catch (error) {
      showToast('error', messageOf(error));
      pullRef.current();
    } finally {
      setBusy(false);
      setBusyText('');
    }
  }, [busy, showToast]);

  const handleCreate = (seats: number) => runBusy('正在布置牌桌', async () => {
    if (!me) return showToast('info', '请先登录寒栖学园通行证');
    const next = await api.createRoom(seats);
    enterRoom(next);
  });

  const handleQuickPlay = async (seats: number) => {
    if (!me) return showToast('info', '请先登录寒栖学园通行证');
    if (busy) return;
    setBusy(true);
    setBusyText('正在摆好牌桌');
    let created: RoomView | null = null;
    try {
      let current = await api.createRoom(seats);
      created = current;
      setBusyText('正在邀请 AI 入席');
      for (let i = 1; i < seats; i += 1) {
        current = await api.addBot(current.code);
        created = current;
      }
      setBusyText('正在发牌');
      current = await api.start(current.code);
      enterRoom(current);
    } catch (error) {
      if (created) enterRoom(created);
      showToast('error', messageOf(error));
    } finally {
      setBusy(false);
      setBusyText('');
    }
  };

  const handleJoin = (code: string) => runBusy('正在叩响牌桌', async () => {
    if (!me) return showToast('info', '请先登录寒栖学园通行证');
    const next = await api.joinRoom(code);
    enterRoom(next);
  });

  const handleAddBot = () => {
    const current = viewRef.current;
    if (!current || busy) return;
    void runBusy('正在邀请 AI', async () => {
      const next = await api.addBot(current.code);
      applyView(next);
    });
  };

  const handleRemoveBot = (botId: number) => {
    const current = viewRef.current;
    if (!current || busy) return;
    void runBusy('正在送别 AI', async () => {
      const next = await api.removeBot(current.code, botId);
      applyView(next);
    });
  };

  const handleStart = () => {
    const current = viewRef.current;
    if (!current || busy) return;
    void runBusy('正在发牌', async () => {
      const next = await api.start(current.code);
      applyView(next);
    });
  };

  const handleFillAndStart = async () => {
    const startView = viewRef.current;
    if (!startView || busy || !startView.isHost) return;
    setBusy(true);
    setBusyText('正在邀请 AI');
    let current = startView;
    try {
      while (current.players.length < current.seats && current.canAddBot) {
        current = await api.addBot(current.code);
        applyView(current);
      }
      setBusyText('正在发牌');
      current = await api.start(current.code);
      applyView(current);
      window.scrollTo(0, 0);
    } catch (error) {
      if (current.version >= startView.version) applyView(current);
      showToast('error', messageOf(error));
    } finally {
      setBusy(false);
      setBusyText('');
    }
  };

  const handleLeave = async () => {
    const current = viewRef.current;
    if (!current) return;
    if (busy) return;
    setBusy(true);
    try {
      if (current.status === 'waiting') {
        try { await api.leave(current.code); } catch { /* 即使房间已被清理也照常离开 */ }
      }
      exitToLanding();
    } finally {
      setBusy(false);
      setBusyText('');
    }
  };

  const handleAction = (cardId: string, action: 'FACE_UP' | 'HARMONY' | 'SUSPICION', targetId?: number) => {
    const current = viewRef.current;
    if (!current || busy) return;
    void runBusy('正在落子', async () => {
      const next = await api.action(current.code, { cardId, action, targetId });
      applyView(next);
    });
  };

  const handlePrompt = (promptId: string, answer: Record<string, unknown>) => {
    const current = viewRef.current;
    if (!current || busy) return;
    void runBusy('正在提交选择', async () => {
      const next = await api.prompt(current.code, promptId, answer);
      applyView(next);
    });
  };

  const handleRematch = () => {
    const current = viewRef.current;
    if (!current || busy || !current.isHost) return;
    void runBusy('正在重开牌局', async () => {
      const next = await api.rematch(current.code);
      applyView(next);
      window.scrollTo(0, 0);
    });
  };

  if (booting && !meta) {
    return (
      <div className="boot-screen">
        <Brand />
        <LoadingDots label="正在推开夜间的门" />
      </div>
    );
  }

  if (bootError || !meta) {
    return (
      <div className="boot-screen">
        <Brand />
        <div className="boot-error">
          <span><Icon name="info" size={22} /></span>
          <h1>牌桌暂时没有回应</h1>
          <p>{bootError || '无法读取卡牌档案，请稍后再试。'}</p>
          <button type="button" className="btn btn--gold" onClick={() => setBootNonce((value) => value + 1)}>
            <Icon name="refresh" size={16} /> 再试一次
          </button>
          <small>接口地址：{API_BASE}</small>
        </div>
      </div>
    );
  }

  return (
    <>
      {!view && (
        <Landing
          meta={meta}
          me={me}
          busy={busy}
          busyText={busyText}
          initialCode={joiningCode}
          onCreateRoom={(seats) => { void handleCreate(seats); }}
          onQuickPlay={(seats) => { void handleQuickPlay(seats); }}
          onJoin={(code) => { void handleJoin(code); }}
          onOpenRules={() => setRulesOpen(true)}
        />
      )}

      {view?.status === 'waiting' && (
        <Lobby
          view={view}
          meta={meta}
          busy={busy}
          busyText={busyText}
          onAddBot={handleAddBot}
          onRemoveBot={handleRemoveBot}
          onStart={handleStart}
          onFillAndStart={() => { void handleFillAndStart(); }}
          onLeave={() => { void handleLeave(); }}
          onOpenRules={() => setRulesOpen(true)}
        />
      )}

      {view && view.status !== 'waiting' && (
        <Game
          view={view}
          meta={meta}
          busy={busy}
          onAction={handleAction}
          onPrompt={handlePrompt}
          onRematch={handleRematch}
          onLeave={() => { void handleLeave(); }}
          onOpenRules={() => setRulesOpen(true)}
        />
      )}

      <RuleModal open={rulesOpen} onClose={() => setRulesOpen(false)} meta={meta} />

      {toast && (
        <div className={`toast toast--${toast.kind}`} role="status" key={toast.id}>
          <span className="toast__dot" />
          <p>{toast.text}</p>
          <button type="button" className="toast__close" onClick={() => setToast(null)} aria-label="关闭提示">
            <Icon name="close" size={15} />
          </button>
        </div>
      )}
    </>
  );
}
