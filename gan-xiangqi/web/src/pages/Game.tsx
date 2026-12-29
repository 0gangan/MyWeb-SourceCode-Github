import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api, errorMessage } from '../api';
import { useAuth } from '../auth';
import XiangqiBoard, {
  XIANGQI_PIECE_LABEL,
  pieceSide,
} from '../components/XiangqiBoard';
import XiangqiTopbar from '../components/XiangqiTopbar';
import type {
  XiangqiGameStatus,
  XiangqiGameVO,
  XiangqiLegalMoveVO,
  XiangqiPlayerVO,
  XiangqiSide,
} from '../types';
import {
  asGameVO,
  connectWs,
  disconnectWs,
  gameTopic,
  onMessage,
  subscribeDestination,
} from '../ws/client';

const SIDE_NAME: Record<XiangqiSide, string> = { RED: '红方', BLACK: '黑方' };
const AI_LEVEL_BY_USER_ID: Record<number, string> = {
  [-101]: 'BEGINNER',
  [-102]: 'INTERMEDIATE',
  [-103]: 'MASTER',
};
// 拿子动效约 0.26 秒；即使立刻点落点，也至少让拿起的姿态完整停留 0.3 秒再提交。
const MIN_PICKUP_TO_MOVE_MS = 300;
// 引擎的着法由服务端直接生成。前端补上“拿起 → 停住 → 落下”的演示，
// 让引擎的拿子与落子之间也有清楚的 0.6 秒观察时间。
const AI_PICKUP_TO_MOVE_MS = 600;
type ActionBusy = 'resign' | 'rematch' | 'undo-request' | 'undo-accept' | 'undo-reject' | 'undo-cancel';
type AiMoveMotion = { before: XiangqiGameVO; moveNo: number; afterStatus: XiangqiGameStatus };

/** 只用于极端网络时序的兜底：仅收到引擎已落子的快照时，还原“已经拿起、尚未落下”的局面。 */
function beforeAiMove(after: XiangqiGameVO): XiangqiGameVO {
  const last = after.lastMove;
  if (!last || last.userId >= 0) return after;
  const board = after.board.map((row) => row.split(''));
  board[last.fromRow][last.fromCol] = last.piece;
  board[last.toRow][last.toCol] = last.captured && last.captured !== '0' ? last.captured : '0';
  const moves = after.moves.filter((mv) => mv.moveNo < last.moveNo);
  let noCapturePlies = 0;
  for (let i = moves.length - 1; i >= 0 && !moves[i].captured; i -= 1) noCapturePlies += 1;
  return {
    ...after,
    status: 'PLAYING',
    sideToMove: last.side,
    board: board.map((row) => row.join('')),
    moves,
    lastMove: moves.length ? moves[moves.length - 1] : null,
    moveCount: last.moveNo - 1,
    noCapturePlies,
    legalMoves: [],
    winnerSide: null,
    winnerUserId: null,
    resultReason: null,
    inCheck: false,
    undoRequest: null,
  };
}

function isAiMoveHolding(game: XiangqiGameVO, motion: AiMoveMotion | null): boolean {
  return !!motion
    && game.status === motion.afterStatus
    && game.moveCount === motion.before.moveCount + 1
    && game.lastMove?.moveNo === motion.moveNo;
}

function PlayerBar({
  side,
  player,
  isMe,
  isTurn,
  status,
  winnerSide,
  inCheck,
  isAi,
  isLifting = false,
}: {
  side: XiangqiSide;
  player: XiangqiPlayerVO;
  isMe: boolean;
  isTurn: boolean;
  status: XiangqiGameStatus;
  winnerSide: XiangqiSide | null;
  inCheck: boolean;
  isAi: boolean;
  isLifting?: boolean;
}) {
  const isRed = side === 'RED';
  return (
    <div
      className={[
        'xq-player-bar',
        isTurn && status === 'PLAYING' ? 'xq-player-bar-turn' : '',
        isMe ? 'xq-player-bar-me' : '',
        winnerSide === side ? 'xq-player-bar-winner' : '',
      ].filter(Boolean).join(' ')}
    >
      <div className="xq-player-main">
        <span className={`xq-mini-disc ${isRed ? 'xq-mini-disc-red' : 'xq-mini-disc-black'}`} aria-hidden="true">
          {isRed ? '帅' : '将'}
        </span>
        <div className="min-w-0">
          <div className="xq-player-name-row">
            <span className="xq-player-name">{player.nickname}</span>
            {isMe && <span className="xq-tag xq-tag-blue">你</span>}
            {isAi && <span className="xq-tag xq-tag-ai">AI 棋手</span>}
          </div>
          <div className="xq-player-sub">
            {SIDE_NAME[side]} · {isRed ? '先手' : '后手'}
            {isMe ? ` · 你执${isRed ? '红' : '黑'}` : ''}
            {isAi ? ' · AI小淦执子' : ''}
          </div>
        </div>
      </div>
      <div className="xq-player-state">
        {winnerSide === side && <span className="xq-result-tag">胜</span>}
        {status === 'PLAYING' && isTurn && (
          <span className={`xq-turn-tag ${inCheck ? 'xq-turn-tag-check' : ''}${isAi ? ' xq-turn-tag-ai' : ''}`}>
            {isAi ? (isLifting ? '落子中' : '思考中') : inCheck ? '被将军' : '行棋中'}
            <span className="xq-turn-dot" aria-hidden="true" />
          </span>
        )}
      </div>
    </div>
  );
}

export default function Game() {
  const { gameId: gameIdParam } = useParams<{ gameId: string }>();
  const gameId = /^\d+$/.test(gameIdParam ?? '') ? Number(gameIdParam) : NaN;
  const navigate = useNavigate();
  const { user } = useAuth();

  const [game, setGame] = useState<XiangqiGameVO | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selected, setSelected] = useState<{ row: number; col: number } | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [actionBusy, setActionBusy] = useState<ActionBusy | null>(null);
  const [confirmResign, setConfirmResign] = useState(false);
  const [notice, setNotice] = useState('');
  const [aiMotion, setAiMotion] = useState<AiMoveMotion | null>(null);
  const movesRef = useRef<HTMLDivElement | null>(null);
  const pickedAtRef = useRef(0);
  const latestGameRef = useRef<XiangqiGameVO | null>(null);
  const aiMotionTimerRef = useRef<number | null>(null);
  const prevUndoRef = useRef<{ userId: number | null; moveCount: number }>({ userId: null, moveCount: 0 });
  const skipUndoResolutionRef = useRef(false);

  const applyIncomingGame = useCallback((next: XiangqiGameVO, options?: { fromMoveResponse?: boolean }) => {
    const previous = latestGameRef.current;
    // 若自己落子的 HTTP 响应比 WebSocket 的引擎落子更晚到，不能拿旧快照把棋盘倒回去。
    if (options?.fromMoveResponse && previous?.lastMove && previous.lastMove.userId < 0
        && previous.moveCount > next.moveCount) {
      return;
    }
    const replyMove = next.lastMove;
    const isNewAiReply = !!previous && previous.gameId === next.gameId
      && next.moveCount > previous.moveCount
      && !!replyMove && replyMove.userId < 0;
    latestGameRef.current = next;
    if (!isNewAiReply || !replyMove) {
      setGame(next);
      return;
    }

    const previousIsTurnBeforeReply = previous.moveCount === next.moveCount - 1
      && previous.status === 'PLAYING' && !previous.undoRequest;
    const before = previousIsTurnBeforeReply ? previous : beforeAiMove(next);
    if (aiMotionTimerRef.current !== null) window.clearTimeout(aiMotionTimerRef.current);
    const motion: AiMoveMotion = { before, moveNo: replyMove.moveNo, afterStatus: next.status };
    setAiMotion(motion);
    const timer = window.setTimeout(() => {
      if (aiMotionTimerRef.current !== timer) return;
      aiMotionTimerRef.current = null;
      setAiMotion((current) => (current === motion ? null : current));
    }, AI_PICKUP_TO_MOVE_MS);
    aiMotionTimerRef.current = timer;
    setGame(next);
  }, []);

  const loadGame = useCallback(
    async (silent: boolean) => {
      if (!Number.isFinite(gameId)) {
        setLoading(false);
        setError('对局不存在');
        return;
      }
      try {
        const res = await api.getGame(gameId);
        if (res.code !== 0) {
          if (!silent) setError(res.message || '对局不存在');
          return;
        }
        applyIncomingGame(res.data);
        if (res.data.status !== 'PLAYING' || res.data.undoRequest) {
          setSelected(null);
          setConfirmResign(false);
        }
        if (!silent) setError('');
      } catch (err) {
        if (!silent) setError(errorMessage(err, '获取对局失败，请检查网络'));
      } finally {
        if (!silent) setLoading(false);
      }
    },
    [gameId, applyIncomingGame],
  );

  useEffect(() => {
    if (aiMotionTimerRef.current !== null) {
      window.clearTimeout(aiMotionTimerRef.current);
      aiMotionTimerRef.current = null;
    }
    latestGameRef.current = null;
    setAiMotion(null);
    setGame(null);
    setSelected(null);
    setError('');
    setNotice('');
    setConfirmResign(false);
    prevUndoRef.current = { userId: null, moveCount: 0 };
    skipUndoResolutionRef.current = false;
    setLoading(true);
    void loadGame(false);
  }, [loadGame]);

  useEffect(() => () => {
    if (aiMotionTimerRef.current !== null) window.clearTimeout(aiMotionTimerRef.current);
  }, []);

  // WebSocket 实时同步；另有低频轮询兜底，断线也不会漏掉对方落子
  useEffect(() => {
    if (!Number.isFinite(gameId)) return;
    connectWs();
    subscribeDestination(gameTopic(gameId));
    const off = onMessage((msg) => {
      if (msg.type !== 'GAME_UPDATE' || msg.gameId !== gameId) return;
      const data = asGameVO(msg.data);
      if (data) {
        applyIncomingGame(data);
        if (data.status !== 'PLAYING' || data.undoRequest) {
          setSelected(null);
          setConfirmResign(false);
        }
      }
    });
    return () => {
      off();
      disconnectWs();
    };
  }, [gameId, applyIncomingGame]);

  // 申请人的悔棋有了结果：对方同意会回退棋谱，拒绝则棋谱保持不变。
  // 本页主动撤销时由 skipUndoResolutionRef 跳过，避免把自撤误提示成对方拒绝。
  useEffect(() => {
    if (!game) {
      prevUndoRef.current = { userId: null, moveCount: 0 };
      return;
    }
    const prev = prevUndoRef.current;
    const current = game.undoRequest?.userId ?? null;
    if (prev.userId !== null && current === null && user?.id === prev.userId) {
      if (skipUndoResolutionRef.current) {
        skipUndoResolutionRef.current = false;
      } else if (game.moveCount < prev.moveCount) {
        setNotice('对方已同意悔棋，棋盘已回退。');
      } else if (game.status === 'PLAYING') {
        setNotice('对方拒绝了悔棋申请。');
      }
    }
    prevUndoRef.current = { userId: current, moveCount: game.moveCount };
  }, [game, user]);

  useEffect(() => {
    if (!Number.isFinite(gameId) || (game && game.status !== 'PLAYING')) return;
    const timer = window.setInterval(() => {
      void loadGame(true);
    }, 1800);
    return () => window.clearInterval(timer);
  }, [gameId, game?.status, loadGame]);

  // 操作提示只短暂停留，避免对方落子后仍显示已经过期的“已同意/已拒绝”。
  useEffect(() => {
    if (!notice) return;
    const timer = window.setTimeout(() => setNotice(''), 5000);
    return () => window.clearTimeout(timer);
  }, [notice]);

  // 棋谱按最新着法在上排列，有新棋时回到顶部，保证刚走的一手始终可见。
  useEffect(() => {
    const el = movesRef.current;
    if (el) el.scrollTop = 0;
  }, [game?.moves.length]);

  const mySide: XiangqiSide | null = game && user
    ? (game.redPlayer.userId === user.id
      ? 'RED'
      : game.blackPlayer.userId === user.id
        ? 'BLACK'
        : null)
    : null;

  const submitMove = async (move: XiangqiLegalMoveVO, delayMs = 0) => {
    if (!game || !mySide || submitting || game.status !== 'PLAYING' || game.undoRequest
        || isAiMoveHolding(game, aiMotion)) return;
    setSubmitting(true);
    setError('');
    setNotice('');
    try {
      // 这段等待只影响落子提交时机，棋子仍保持被拿起的姿态，期间重复点击会被 submitting 拦截。
      if (delayMs > 0) {
        await new Promise<void>((resolve) => window.setTimeout(resolve, delayMs));
      }
      const res = await api.move(game.gameId, {
        fromRow: move.fromRow,
        fromCol: move.fromCol,
        toRow: move.toRow,
        toCol: move.toCol,
      });
      if (res.code !== 0) {
        setError(res.message || '这一步走不了');
        setSelected(null);
        void loadGame(true);
        return;
      }
      applyIncomingGame(res.data, { fromMoveResponse: true });
      setSelected(null);
      if (res.data.status !== 'PLAYING') {
        setConfirmResign(false);
      }
    } catch (err) {
      setError(errorMessage(err, '落子失败，请检查网络后重试'));
      setSelected(null);
      void loadGame(true);
    } finally {
      setSubmitting(false);
    }
  };

  const handlePointClick = (row: number, col: number) => {
    if (!game || game.status !== 'PLAYING' || submitting || game.undoRequest) return;
    if (isAiMoveHolding(game, aiMotion)) return;
    if (!mySide || mySide !== game.sideToMove) return;
    const piece = game.board[row]?.[col] ?? '0';
    if (selected) {
      const move = game.legalMoves.find(
        (m) => m.fromRow === selected.row && m.fromCol === selected.col
          && m.toRow === row && m.toCol === col,
      );
      if (move) {
        const waited = performance.now() - pickedAtRef.current;
        void submitMove(move, Math.max(0, MIN_PICKUP_TO_MOVE_MS - waited));
        return;
      }
      if (piece !== '0' && pieceSide(piece) === mySide) {
        // 换拿另一枚己方棋子时重新计时；重复点同一枚不刷新，避免拖长最早那次拿起。
        if (selected.row !== row || selected.col !== col) pickedAtRef.current = performance.now();
        setSelected({ row, col });
        return;
      }
      setSelected(null);
      return;
    }
    if (piece !== '0' && pieceSide(piece) === mySide) {
      pickedAtRef.current = performance.now();
      setSelected({ row, col });
    }
  };

  const handleResign = async () => {
    if (!game || actionBusy || isAiMoveHolding(game, aiMotion)) return;
    setActionBusy('resign');
    setError('');
    setNotice('');
    try {
      const res = await api.resign(game.gameId);
      if (res.code !== 0) {
        setError(res.message || '认输失败');
        return;
      }
      applyIncomingGame(res.data);
      setConfirmResign(false);
      setSelected(null);
    } catch (err) {
      setError(errorMessage(err, '认输失败，请稍后再试'));
    } finally {
      setActionBusy(null);
    }
  };

  const handleRequestUndo = async () => {
    if (!game || actionBusy || submitting || game.undoRequest || isAiMoveHolding(game, aiMotion)) return;
    setActionBusy('undo-request');
    setError('');
    setNotice('');
    try {
      const res = await api.requestUndo(game.gameId);
      if (res.code !== 0) {
        setError(res.message || (aiGame ? '悔棋失败' : '申请悔棋失败'));
        void loadGame(true);
        return;
      }
      applyIncomingGame(res.data);
      setSelected(null);
      setConfirmResign(false);
      if (aiGame) {
        setNotice('已悔棋，棋盘已回退到你上次走棋之前。');
      }
    } catch (err) {
      setError(errorMessage(err, aiGame ? '悔棋失败，请稍后再试' : '申请悔棋失败，请稍后再试'));
      void loadGame(true);
    } finally {
      setActionBusy(null);
    }
  };

  const handleRespondUndo = async (accept: boolean) => {
    if (!game || actionBusy || submitting || isAiMoveHolding(game, aiMotion)) return;
    setActionBusy(accept ? 'undo-accept' : 'undo-reject');
    setError('');
    setNotice('');
    try {
      const res = await api.respondUndo(game.gameId, accept);
      if (res.code !== 0) {
        setError(res.message || '回应悔棋申请失败');
        void loadGame(true);
        return;
      }
      applyIncomingGame(res.data);
      setSelected(null);
      setConfirmResign(false);
      setNotice(accept ? '已同意悔棋，棋盘已回退到对方走棋之前。' : '已拒绝对方的悔棋申请。');
    } catch (err) {
      setError(errorMessage(err, '回应悔棋申请失败，请稍后再试'));
      void loadGame(true);
    } finally {
      setActionBusy(null);
    }
  };

  const handleCancelUndo = async () => {
    if (!game || actionBusy || submitting || isAiMoveHolding(game, aiMotion)) return;
    skipUndoResolutionRef.current = true;
    setActionBusy('undo-cancel');
    setError('');
    setNotice('');
    try {
      const res = await api.cancelUndo(game.gameId);
      if (res.code !== 0) {
        skipUndoResolutionRef.current = false;
        setError(res.message || '撤销悔棋申请失败');
        void loadGame(true);
        return;
      }
      applyIncomingGame(res.data);
      setNotice('已撤销悔棋申请，可以继续走棋。');
    } catch (err) {
      skipUndoResolutionRef.current = false;
      setError(errorMessage(err, '撤销悔棋申请失败，请稍后再试'));
      void loadGame(true);
    } finally {
      setActionBusy(null);
    }
  };

  const handleRematch = async () => {
    if (actionBusy) return;
    setActionBusy('rematch');
    setError('');
    try {
      if (aiGame) {
        const res = await api.createAiGame(aiLevelCode);
        if (res.code !== 0) {
          setError(res.message || 'AI 棋手暂时无法应战');
          return;
        }
        navigate(`/game/${res.data.gameId}`);
        return;
      }
      const res = await api.createRoom();
      if (res.code !== 0) {
        setError(res.message || '创建房间失败');
        return;
      }
      navigate(`/room/${res.data.roomCode}`);
    } catch (err) {
      setError(errorMessage(err, aiGame ? 'AI 棋手暂时无法应战，请稍后再试' : '创建房间失败，请稍后再试'));
    } finally {
      setActionBusy(null);
    }
  };

  if (loading && !game) {
    return (
      <div className="xq-shell">
        <div className="mx-auto w-full max-w-6xl px-4 py-5 sm:px-6 sm:py-7">
          <XiangqiTopbar backLabel="返回象棋大厅" />
          <div className="xq-state-card">
            <span className="xq-loader" aria-hidden="true" />
            <p>正在载入棋局…</p>
          </div>
        </div>
      </div>
    );
  }

  if (!game) {
    return (
      <div className="xq-shell">
        <div className="mx-auto w-full max-w-6xl px-4 py-5 sm:px-6 sm:py-7">
          <XiangqiTopbar backLabel="返回象棋大厅" />
          <div className="xq-state-card">
            <div className="xq-state-glyph" aria-hidden="true">棋</div>
            <h1>无法打开这局棋</h1>
            <p>{error || '对局可能不存在，或链接有误。'}</p>
            <button
              type="button"
              className="xq-btn xq-btn-primary"
              onClick={() => navigate('/lobby')}
            >
              返回象棋大厅
            </button>
          </div>
        </div>
      </div>
    );
  }

  const aiMotionActive = isAiMoveHolding(game, aiMotion);
  // 引擎的快照到时，先展示“已拿起、尚未落下”的上一时刻，0.6 秒后再落到终局画面。
  const viewGame = aiMotionActive && aiMotion ? aiMotion.before : game;
  const playing = viewGame.status === 'PLAYING';
  const isPlayer = mySide !== null;
  const flipped = mySide === 'BLACK';
  const topSide: XiangqiSide = flipped ? 'RED' : 'BLACK';
  const bottomSide: XiangqiSide = flipped ? 'BLACK' : 'RED';
  const playerOf = (side: XiangqiSide) => (side === 'RED' ? viewGame.redPlayer : viewGame.blackPlayer);
  const myTurn = playing && mySide !== null && viewGame.sideToMove === mySide;
  const selectedPiece = selected ? viewGame.board[selected.row]?.[selected.col] ?? '0' : '0';
  const undoRequest = viewGame.undoRequest;
  const undoRequestMine = !!undoRequest && undoRequest.userId === user?.id;
  const hasOwnMove = !!mySide && viewGame.moves.some((mv) => mv.userId === user?.id);
  const aiSide: XiangqiSide | null = viewGame.redPlayer.userId < 0
    ? 'RED'
    : viewGame.blackPlayer.userId < 0 ? 'BLACK' : null;
  const aiGame = aiSide !== null;
  const aiLevelCode = aiSide ? AI_LEVEL_BY_USER_ID[playerOf(aiSide).userId] ?? 'INTERMEDIATE' : 'INTERMEDIATE';
  const aiThinking = playing && !undoRequest && aiSide !== null && viewGame.sideToMove === aiSide && aiSide !== mySide;
  const aiLifting = aiMotionActive && aiSide !== null;

  let headline: string;
  let detail: string;
  if (playing) {
    if (undoRequest) {
      if (!isPlayer) {
        headline = '观战中';
        detail = `${undoRequest.nickname}申请悔棋，等待对手回应。`;
      } else if (undoRequestMine) {
        headline = '等待对方回应悔棋';
        detail = undoRequest.undoPlies === 2
          ? '你申请撤回最近一步；对方已应招，同意后会一并撤回对方随后的那一步，回到你上次走棋之前。'
          : '你申请撤回最近一步，对方同意后棋盘会回到你上次走棋之前。';
      } else {
        headline = '对方申请悔棋';
        detail = undoRequest.undoPlies === 2
          ? `${undoRequest.nickname}想撤回最近一步，并一并撤回你随后的应招。同意后会回到对方上次走棋之前。`
          : `${undoRequest.nickname}想撤回最近一步。同意后棋盘会回到对方上次走棋之前。`;
      }
    } else if (!isPlayer) {
      headline = '观战中';
      detail = `现在轮到${SIDE_NAME[viewGame.sideToMove]}走棋${viewGame.inCheck ? '，正被将军' : ''}。`;
    } else if (aiLifting) {
      headline = 'AI小淦正在落子';
      detail = `AI小淦已拿起「${XIANGQI_PIECE_LABEL[game.lastMove?.piece ?? ''] ?? '棋子'}」，稍候落子。`;
    } else if (myTurn) {
      headline = viewGame.inCheck ? '将军！轮到你应将' : '轮到你走棋';
      detail = selected && selectedPiece !== '0'
        ? `已选中「${XIANGQI_PIECE_LABEL[selectedPiece] ?? selectedPiece}」，点击高亮落点完成走子。`
        : (viewGame.inCheck ? '你正被将军，请走出能化解的一步。' : '点击己方棋子，再点高亮落点落子。');
    } else if (aiThinking) {
      headline = viewGame.inCheck ? '将军！AI小淦正在应将' : 'AI小淦正在思考';
      detail = 'AI 棋手正在推演局面，落子后棋盘会自动同步。';
    } else {
      headline = viewGame.inCheck ? '将军！等待对方应将' : '等待对方落子';
      detail = '对方正在思考，落子后棋盘会自动同步。';
    }
  } else if (viewGame.status === 'DRAW') {
    headline = '和棋';
    detail = viewGame.resultReason || '双方握手言和。';
  } else {
    const winnerSide = viewGame.winnerSide;
    const winnerName = winnerSide ? SIDE_NAME[winnerSide] : '胜方';
    if (!isPlayer) {
      headline = `${winnerName}获胜`;
    } else if (winnerSide === mySide) {
      headline = '你赢了！';
    } else {
      headline = '惜败';
    }
    detail = `${viewGame.resultReason || '对局结束'} · ${winnerName}获胜`;
  }

  const statusPill = playing
    ? (undoRequest ? '悔棋待回应' : aiMotionActive ? 'AI小淦落子中' : viewGame.inCheck ? '将军' : aiThinking ? 'AI小淦思考中' : '对局进行中')
    : viewGame.status === 'DRAW'
      ? '和棋'
      : '对局结束';

  return (
    <div className="xq-shell">
      <div className="mx-auto w-full max-w-6xl px-4 py-5 sm:px-6 sm:py-7">
        <XiangqiTopbar backLabel="返回象棋大厅" backTo="/lobby" />

        <div className="xq-game-heading">
          <div>
            <div className="xq-eyebrow">
              <span className="xq-eyebrow-line" />
              XIANGQI · 对局
            </div>
            <h1 className="xq-game-title">
              中国象棋
              <span className="xq-game-room-tag">房间 {viewGame.roomCode}</span>
            </h1>
          </div>
          <div
            className={`xq-status-pill ${playing ? (undoRequest ? 'xq-status-undo' : viewGame.inCheck ? 'xq-status-check' : 'xq-status-live') : 'xq-status-over'}`}
          >
            <span className="xq-status-pill-dot" aria-hidden="true" />
            {statusPill}
          </div>
        </div>

        <div className="xq-game-layout">
          <section className="xq-board-column">
            <PlayerBar
              side={topSide}
              player={playerOf(topSide)}
              isMe={mySide === topSide}
              isTurn={playing && !undoRequest && viewGame.sideToMove === topSide}
              status={viewGame.status}
              winnerSide={viewGame.winnerSide}
              inCheck={viewGame.inCheck}
              isAi={playerOf(topSide).userId < 0}
              isLifting={aiLifting && playerOf(topSide).userId < 0}
            />

            <XiangqiBoard
              board={viewGame.board}
              legalMoves={viewGame.legalMoves}
              selected={aiMotionActive && game.lastMove
                ? { row: game.lastMove.fromRow, col: game.lastMove.fromCol }
                : selected}
              sideToMove={viewGame.sideToMove}
              status={viewGame.status}
              lastMove={viewGame.lastMove}
              inCheck={viewGame.inCheck}
              resultReason={viewGame.resultReason}
              flipped={flipped}
              onPointClick={handlePointClick}
            />

            <PlayerBar
              side={bottomSide}
              player={playerOf(bottomSide)}
              isMe={mySide === bottomSide}
              isTurn={playing && !undoRequest && viewGame.sideToMove === bottomSide}
              status={viewGame.status}
              winnerSide={viewGame.winnerSide}
              inCheck={viewGame.inCheck}
              isAi={playerOf(bottomSide).userId < 0}
              isLifting={aiLifting && playerOf(bottomSide).userId < 0}
            />

            <div className="xq-board-caption">
              <span><i className="xq-legend-dot" aria-hidden="true" />可落子</span>
              <span><i className="xq-legend-ring" aria-hidden="true" />可吃子</span>
              <span className="xq-caption-tip">
                {flipped ? '已按黑方视角翻转棋盘' : '红方在下 · 黑方在上'}
              </span>
            </div>
          </section>

          <aside className="xq-game-aside">
            <div className={`xq-side-card xq-game-status-card ${!playing ? 'xq-game-status-finished' : ''}`}>
              <div className="xq-section-kicker">行棋状态</div>
              <h2 className="xq-status-headline">{headline}</h2>
              <p className="xq-side-desc">{detail}</p>

              {playing && viewGame.inCheck && (
                <div className="xq-check-banner">
                  <span aria-hidden="true">将</span>
                  {myTurn ? '你正被将军，必须应将' : `${SIDE_NAME[viewGame.sideToMove]}正被将军`}
                </div>
              )}

              {playing && isPlayer && undoRequest && (
                <div className={`xq-undo-panel${undoRequestMine ? ' xq-undo-panel-mine' : ''}`}>
                  <div className="xq-undo-title">
                    <span className="xq-undo-icon" aria-hidden="true">悔</span>
                    <span>{undoRequestMine ? '已申请悔棋，等待对方回应' : `${undoRequest.nickname} 申请悔棋`}</span>
                  </div>
                  <p className="xq-undo-text">
                    {undoRequestMine
                      ? `同意后将撤回你最近一步${undoRequest.undoPlies === 2 ? '，以及对方随后的应招' : ''}。`
                      : `同意后，棋盘将回到对方上次走棋之前${undoRequest.undoPlies === 2 ? '（会一并撤回随后的应招）' : ''}。`}
                  </p>
                  {undoRequestMine ? (
                    <button
                      type="button"
                      className="xq-btn xq-btn-ghost xq-undo-cancel"
                      onClick={() => void handleCancelUndo()}
                      disabled={actionBusy !== null || submitting}
                    >
                      {actionBusy === 'undo-cancel' ? '撤销中…' : '撤销申请'}
                    </button>
                  ) : (
                    <div className="xq-undo-actions">
                      <button
                        type="button"
                        className="xq-btn xq-btn-primary"
                        onClick={() => void handleRespondUndo(true)}
                        disabled={actionBusy !== null || submitting}
                      >
                        {actionBusy === 'undo-accept' ? '处理中…' : '同意悔棋'}
                      </button>
                      <button
                        type="button"
                        className="xq-btn xq-btn-ghost"
                        onClick={() => void handleRespondUndo(false)}
                        disabled={actionBusy !== null || submitting}
                      >
                        {actionBusy === 'undo-reject' ? '处理中…' : '拒绝'}
                      </button>
                    </div>
                  )}
                </div>
              )}

              {notice && <p className="xq-notice" role="status">{notice}</p>}
              {error && <p className="xq-error" role="alert">{error}</p>}

              {playing && isPlayer && !undoRequest && !confirmResign && (
                <div className="xq-game-actions">
                  <button
                    type="button"
                    className="xq-btn xq-btn-ghost xq-undo-request-btn"
                    onClick={() => void handleRequestUndo()}
                    disabled={!hasOwnMove || actionBusy !== null || submitting || aiMotionActive}
                    title={!hasOwnMove
                      ? '你还没有走过棋，暂时不能悔棋'
                      : aiGame
                        ? '人机对局可直接悔棋：撤回你最近一步，若AI小淦已应招会一并撤回'
                        : '申请撤回自己最近一步；若对方已应招会一并撤回，需对方同意后生效'}
                  >
                    {actionBusy === 'undo-request' ? (aiGame ? '悔棋中…' : '申请中…') : '悔棋'}
                  </button>
                  <button
                    type="button"
                    className="xq-btn xq-btn-danger-ghost"
                    onClick={() => setConfirmResign(true)}
                    disabled={actionBusy !== null || submitting || aiMotionActive}
                  >
                    认输
                  </button>
                  <p className="xq-undo-hint">
                    {aiMotionActive
                      ? 'AI小淦正在落子，请稍候。'
                      : hasOwnMove
                      ? (aiGame
                        ? '人机对局可直接悔棋；若AI小淦已应招，会一并撤回。'
                        : '悔棋需对方同意；若对方已应招，会一并撤回。')
                      : '走过第一步后可以申请悔棋。'}
                  </p>
                </div>
              )}

              {playing && isPlayer && !undoRequest && confirmResign && !aiMotionActive && (
                <div className="xq-confirm-box">
                  <p>确定认输？本局将判你负。</p>
                  <div className="xq-confirm-actions">
                    <button
                      type="button"
                      className="xq-btn xq-btn-danger"
                      onClick={handleResign}
                      disabled={actionBusy !== null}
                    >
                      {actionBusy === 'resign' ? '提交中…' : '确认认输'}
                    </button>
                    <button
                      type="button"
                      className="xq-btn xq-btn-ghost"
                      onClick={() => setConfirmResign(false)}
                      disabled={actionBusy !== null}
                    >
                      再想想
                    </button>
                  </div>
                </div>
              )}

              {playing && !isPlayer && (
                <p className="xq-spectator-note">你正在观战，只有对局双方可以走棋、悔棋与认输。</p>
              )}

              {!playing && (
                <div className="xq-result-actions">
                  <button
                    type="button"
                    className="xq-btn xq-btn-primary"
                    onClick={handleRematch}
                    disabled={actionBusy !== null}
                  >
                    {actionBusy === 'rematch' ? (aiGame ? '正在开局…' : '正在创建…') : '再来一局'}
                  </button>
                  <button
                    type="button"
                    className="xq-btn xq-btn-ghost"
                    onClick={() => navigate('/lobby')}
                    disabled={actionBusy !== null}
                  >
                    返回大厅
                  </button>
                </div>
              )}
            </div>

            <div className="xq-side-card xq-moves-card">
              <div className="xq-card-head">
                <div className="xq-section-kicker">棋谱</div>
                <span className="xq-move-count">已走 {viewGame.moveCount} 手</span>
              </div>
              {viewGame.moves.length === 0 ? (
                <div className="xq-moves-empty">
                  <span className="xq-empty-seal" aria-hidden="true">谱</span>
                  <p>红方先行，静候第一手。</p>
                  <small>每一步棋都会记在这里</small>
                </div>
              ) : (
                <div className="xq-moves-scroll" ref={movesRef} aria-label="棋谱记录">
                  {viewGame.moves.slice().reverse().map((mv, index) => (
                    <div
                      key={mv.moveNo}
                      className={[
                        'xq-move-row',
                        mv.side === 'RED' ? 'xq-move-row-red' : 'xq-move-row-black',
                        index === 0 ? 'xq-move-row-latest' : '',
                      ].filter(Boolean).join(' ')}
                    >
                      <span className="xq-move-index">{mv.moveNo}</span>
                      <span className={`xq-move-side ${mv.side === 'RED' ? 'xq-move-side-red' : 'xq-move-side-black'}`}>
                        {mv.side === 'RED' ? '红' : '黑'}
                      </span>
                      <span className="xq-move-notation">{mv.notation.replace(/车/g, '車')}</span>
                      {mv.captured && (
                        <span className="xq-move-capture">
                          吃{XIANGQI_PIECE_LABEL[mv.captured] ?? mv.captured}
                        </span>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="xq-side-card xq-game-rules">
              <div className="xq-section-kicker">规则速览</div>
              <p>
                {aiGame
                  ? '红方先行 · 将死或困毙获胜 · 人机对局可直接悔棋 · 六十回合无吃子判和 · 认输即负'
                  : '红方先行 · 将死或困毙获胜 · 悔棋需对方同意 · 六十回合无吃子判和 · 认输即负'}
              </p>
            </div>
          </aside>
        </div>
      </div>
    </div>
  );
}
