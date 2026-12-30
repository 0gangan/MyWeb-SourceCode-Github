import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { connectWs, subscribeDestination, onMessage, sendGameAction } from '../ws/client';
import { useUserStore } from '../store/useUserStore';
import { useGameStore } from '../store/useGameStore';
import { useVoice } from '../hooks/useVoice';
import GameTable from '../components/GameTable';
import RoleGallery from '../components/RoleGallery';
import VoicePanel from '../components/VoicePanel';
import type { GameVO, NightInfo, RoleKey } from '../types';
import {
  ROLE_NAME,
  ROLE_SKILL,
  getRoleImage,
  roleFaction,
  FACTION_NAME,
} from '../utils/roles';

const PHASE_LABEL: Record<string, string> = {
  WAITING: '等待开局',
  NIGHT: '黑夜阶段',
  PROPOSE: '提名队员',
  TEAM_VOTE: '名单投票',
  QUEST: '任务执行',
  ASSASSIN: '刺杀梅林',
  FINISHED: '对局结束',
};

/** 任务记录列表（桌面端在左栏，移动端在「语音 · 开麦」下方复用同一份内容） */
function TaskHistoryCards({ game }: { game: GameVO }) {
  if (!game.questHistory || game.questHistory.length === 0) {
    return <p className="text-xs text-gray-500">暂无任务记录</p>;
  }
  return (
    <div className="flex flex-col gap-2">
      {game.questHistory.map((rec) => {
        const names = rec.seats
          .map((s) => game.players[s]?.nickname ?? '')
          .filter(Boolean)
          .join('、');
        return (
          <div
            key={rec.round}
            className={`rounded-lg border p-2 ${
              rec.success ? 'border-emerald-400/50 bg-emerald-400/10' : 'border-red-400/50 bg-red-400/10'
            }`}
          >
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-gray-200">
                第 {rec.round} 轮
              </span>
              <span
                className={`text-sm font-bold ${rec.success ? 'text-emerald-600' : 'text-rose-600'}`}
              >
                {rec.success ? '✓' : '✗'}
              </span>
            </div>
            <div className="mt-1 text-[11px] leading-relaxed text-gray-300">
              {names || '—'}
            </div>
            <div className="mt-1 flex gap-3 text-[10px]">
              <span className="text-emerald-600">成功 {rec.successCount}</span>
              <span className="text-rose-600">失败 {rec.failCount}</span>
            </div>
          </div>
        );
      })}
    </div>
  );
}

export default function Game() {
  const { gameId } = useParams<{ gameId: string }>();
  const navigate = useNavigate();
  const user = useUserStore((s) => s.user);
  const { game, nightInfo, gameOver, setGame, setNightInfo, setGameOver } = useGameStore();

  const [selectedTeam, setSelectedTeam] = useState<number[]>([]);
  const [myVote, setMyVote] = useState<boolean | null>(null);
  const [myQuestVote, setMyQuestVote] = useState<boolean | null>(null);
  const [questResult, setQuestResult] = useState<{ success: boolean; round: number } | null>(null);
  const [error, setError] = useState('');

  const gid = Number(gameId);
  const playerIds = game?.players.map((p) => p.userId) ?? [];

  // 开麦：随时可开，mesh 广播
  const voice = useVoice(user?.id, playerIds);

  const refreshGame = async () => {
    try {
      const res = await api.getGame(gid);
      if (res.data.code === 0) {
        setGame(res.data.data);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : '获取对局失败');
    }
  };

  // 主动拉取本人夜间身份信息（开局时一次性推送可能在页面跳转前被错过）
  const refreshNight = async () => {
    if (!user?.id) return;
    try {
      const res = await api.getNight(gid);
      if (res.data.code === 0) {
        setNightInfo(res.data.data);
      }
    } catch {
      // 对局可能已结束或尚未开局，忽略
    }
  };

  useEffect(() => {
    refreshGame();
    refreshNight();
  }, [gid, user?.id]);

  useEffect(() => {
    if (!user) return;
    connectWs();
    subscribeDestination(`/topic/game/${gid}`);
    const off = onMessage((msg) => {
      switch (msg.type) {
        case 'NIGHT_INFO':
          setNightInfo(msg.data as NightInfo);
          break;
        case 'PHASE_CHANGE':
          setGame(msg.data as GameVO);
          break;
        case 'QUEST_RESULT': {
          const data = msg.data as { success: boolean; round: number };
          setQuestResult({ success: data.success, round: data.round });
          refreshGame();
          break;
        }
        case 'PROPOSE_TEAM':
        case 'TEAM_VOTE_RESULT':
        case 'ASSASSIN_PHASE':
        case 'GAME_OVER':
          if (msg.type === 'GAME_OVER') {
            setGameOver(msg.data as never);
          }
          refreshGame();
          break;
        default:
          break;
      }
    });
    return off;
  }, [gid, user]);

  // 进入新的名单投票阶段时，重置本轮投票状态
  useEffect(() => {
    if (game?.phase === 'TEAM_VOTE') {
      setMyVote(null);
    }
    if (game?.phase === 'QUEST') {
      setMyQuestVote(null);
      setQuestResult(null);
    }
  }, [game?.phase]);

  const mySeat = game?.players.find((p) => p.userId === user?.id)?.seat ?? null;
  const myRole = game?.players.find((p) => p.userId === user?.id)?.role ?? null;

  // 自己视角的角色（优先夜间身份信息）
  const myRoleKey: RoleKey | null = (nightInfo?.role as RoleKey) ?? (myRole as RoleKey) ?? null;
  const displayRole: RoleKey | null = myRoleKey;
  const displayFaction = displayRole ? roleFaction(displayRole) : (nightInfo?.faction ?? null);
  const isGoodFaction = displayFaction === 'GOOD';

  const teamSizeNeeded = (() => {
    if (!game) return 0;
    const table: Record<number, number[]> = {
      5: [2, 3, 2, 3, 3],
      6: [2, 3, 4, 3, 4],
      7: [2, 3, 3, 4, 4],
      8: [3, 4, 4, 5, 5],
      9: [3, 4, 4, 5, 5],
      10: [3, 4, 4, 5, 5],
    };
    return table[game.players.length]?.[game.roundNo - 1] ?? 0;
  })();

  const toggleTeam = (seat: number) => {
    setSelectedTeam((prev) => {
      if (prev.includes(seat)) return prev.filter((s) => s !== seat);
      if (prev.length >= teamSizeNeeded) return prev;
      return [...prev, seat];
    });
  };

  const handlePropose = () => {
    if (selectedTeam.length !== teamSizeNeeded) return;
    sendGameAction(gid, 'propose', { seat: mySeat, playerSeats: selectedTeam });
    setSelectedTeam([]);
  };

  const handleVote = (approve: boolean) => {
    setMyVote(approve);
    sendGameAction(gid, 'vote', { seat: mySeat, approve });
  };

  const handleQuestVote = (success: boolean) => {
    // 忠臣只能投成功（后端也会强制纠正，这里直接拦截，避免误导）
    if (!success && isGoodFaction) return;
    setMyQuestVote(success);
    sendGameAction(gid, 'quest', { seat: mySeat, success });
  };

  const handleAssassinate = (targetSeat: number) => {
    sendGameAction(gid, 'assassinate', { seat: mySeat, targetSeat });
  };

  const isMyTurn = game?.phase === 'PROPOSE' && game.leaderSeat === mySeat;
  const inTeam = game?.currentTeam.includes(mySeat ?? -1) ?? false;
  const isAssassin = myRole === 'ASSASSIN';

  // 说话者昵称列表
  const speakerNames = [
    ...(voice.micOn ? [user?.username ?? '我'] : []),
    ...voice.remoteIds.map(
      (uid) => game?.players.find((p) => p.userId === uid)?.nickname ?? `玩家${uid}`,
    ),
  ].filter(Boolean) as string[];

  if (!game) {
    return (
      <div className="flex h-screen items-center justify-center">
        <p className="text-gray-400">加载对局中…</p>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen flex-col lg:h-screen lg:overflow-hidden">
      {/* 顶部栏 */}
      <header className="flex h-12 flex-shrink-0 items-center justify-between border-b border-night-600 bg-night-800/80 px-4">
        <div className="flex items-center gap-2 font-bold text-gold-400">
          <span className="grid h-7 w-7 place-items-center rounded-full bg-gradient-to-br from-gold-400 to-gold-500 text-sm text-white">
            阿
          </span>
          阿瓦隆
        </div>
        <div className="rounded-full border border-gold-500 bg-night-700 px-3 py-1 text-sm font-semibold text-gold-400">
          第 {game.roundNo} 轮 · {PHASE_LABEL[game.phase] ?? game.phase}
        </div>
        <div className="flex gap-4 text-sm font-semibold">
          <span className="text-blue-600">忠臣 {game.goodWins} 胜</span>
          <span className="text-rose-600">爪牙 {game.evilWins} 胜</span>
        </div>
      </header>

      {/* 主体 */}
      <div className="grid flex-1 grid-cols-1 gap-3 p-3 lg:grid-cols-[220px_1fr_360px]">
        {/* 左侧：任务历史表（仅桌面端显示；移动端在「语音 · 开麦」下方） */}
        <div className="hidden rounded-2xl border border-night-600 bg-night-800/60 p-3 lg:order-1 lg:block lg:min-h-0 lg:overflow-auto">
          <h3 className="mb-2 text-xs tracking-wider text-gray-400">任务记录</h3>
          <TaskHistoryCards game={game} />
        </div>

        {/* 中：对局桌 */}
        <div className="relative order-1 min-h-[440px] rounded-2xl border border-night-600 bg-night-800/40 p-2 lg:order-2 lg:min-h-0">
          <GameTable
            players={game.players}
            leaderSeat={game.leaderSeat}
            currentTeam={game.currentTeam}
            selfUserId={user?.id ?? -1}
            questResults={game.questResults}
            roundNo={game.roundNo}
            phase={game.phase}
            myRole={myRoleKey}
            visiblePlayers={nightInfo?.visiblePlayers ?? []}
          />
        </div>

        {/* 右侧栏 */}
        <div className="order-3 flex flex-col gap-2 lg:min-h-0 lg:overflow-hidden">
          {/* 身份卡 */}
          <div className="flex-shrink-0 rounded-xl border border-night-600 bg-night-800 p-3">
            <h3 className="mb-2 text-xs tracking-wider text-gray-400">我的身份</h3>
            {displayRole ? (
              <div className="flex items-center gap-3">
                <div className="w-20 flex-shrink-0 overflow-hidden rounded-lg border-2 border-gold-500">
                  <img src={getRoleImage(displayRole)} alt={ROLE_NAME[displayRole]} className="w-full" />
                </div>
                <div>
                  <div className="text-lg font-bold">{ROLE_NAME[displayRole]}</div>
                  <div
                    className={`text-xs ${displayFaction === 'GOOD' ? 'text-blue-600' : 'text-rose-600'}`}
                  >
                    {displayFaction ? FACTION_NAME[displayFaction] : ''} ·{' '}
                    {displayFaction === 'GOOD' ? '正义方' : '邪恶方'}
                  </div>
                  <div className="mt-1 text-xs leading-relaxed text-gray-400">
                    {ROLE_SKILL[displayRole]}
                  </div>
                </div>
              </div>
            ) : (
              <p className="text-sm text-gray-500">等待分配身份…</p>
            )}
          </div>

          {/* 语音面板 */}
          <div className="flex-shrink-0 rounded-xl border border-night-600 bg-night-800 p-3">
            <h3 className="mb-2 text-xs tracking-wider text-gray-400">语音 · 开麦</h3>
            <VoicePanel
              micOn={voice.micOn}
              volume={voice.volume}
              speakingNames={speakerNames}
              error={voice.error}
              onToggleMic={voice.toggleMic}
            />
          </div>

          {/* 移动端：任务记录移到「语音 · 开麦」下方；桌面端由上方的左侧栏显示 */}
          <div className="flex-shrink-0 rounded-xl border border-night-600 bg-night-800 p-3 lg:hidden">
            <h3 className="mb-2 text-xs tracking-wider text-gray-400">任务记录</h3>
            <TaskHistoryCards game={game} />
          </div>

          {/* 操作区 */}
          <div className="flex-shrink-0 rounded-xl border border-night-600 bg-night-800 p-3">
            <h3 className="mb-2 text-xs tracking-wider text-gray-400">操作</h3>
            {isMyTurn && (
              <div className="flex flex-col gap-2">
                <p className="text-xs text-gray-400">
                  你是队长，请选择 {teamSizeNeeded} 名队员
                </p>
                <div className="flex flex-wrap gap-1.5">
                  {game.players.map((p) => (
                    <button
                      key={p.seat}
                      type="button"
                      onClick={() => toggleTeam(p.seat)}
                      className={`rounded-lg border px-2 py-1 text-xs transition
                        ${selectedTeam.includes(p.seat)
                          ? 'border-emerald-400 bg-emerald-400/20 text-emerald-600'
                          : 'border-night-600 bg-night-700 text-gray-200 hover:border-gold-400'}`}
                    >
                      {p.nickname}
                    </button>
                  ))}
                </div>
                <button
                  type="button"
                  className="btn-primary w-full"
                  disabled={selectedTeam.length !== teamSizeNeeded}
                  onClick={handlePropose}
                >
                  提交名单
                </button>
              </div>
            )}

            {game.phase === 'TEAM_VOTE' && mySeat !== null && (
              <div className="flex flex-col gap-2">
                <p className="text-xs text-gray-400">对当前名单投票</p>
                <div className="flex gap-1.5">
                  {game.currentTeam.map((s) => (
                    <span key={s} className="rounded bg-night-700 px-2 py-1 text-xs">
                      {game.players[s]?.nickname}
                    </span>
                  ))}
                </div>
                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={myVote !== null}
                    className={`flex-1 rounded-lg py-2 font-semibold text-white transition disabled:cursor-not-allowed disabled:opacity-60 ${
                      myVote === true
                        ? 'bg-blue-700 ring-2 ring-blue-300'
                        : 'bg-gradient-to-r from-blue-600 to-blue-500 hover:from-blue-500 hover:to-blue-400'
                    }`}
                    onClick={() => handleVote(true)}
                  >
                    同意
                  </button>
                  <button
                    type="button"
                    disabled={myVote !== null}
                    className={`flex-1 rounded-lg py-2 font-semibold text-white transition disabled:cursor-not-allowed disabled:opacity-60 ${
                      myVote === false
                        ? 'bg-red-700 ring-2 ring-red-300'
                        : 'bg-gradient-to-r from-red-600 to-red-500 hover:from-red-500 hover:to-red-400'
                    }`}
                    onClick={() => handleVote(false)}
                  >
                    反对
                  </button>
                </div>
                {myVote !== null && (
                  <p className="text-center text-xs text-gray-400">
                    已投「{myVote ? '同意' : '反对'}」，等待其他玩家…
                  </p>
                )}
              </div>
            )}

            {game.phase === 'QUEST' && inTeam && (
              <div className="flex flex-col gap-2">
                <p className="text-xs text-gray-400">
                  {isGoodFaction
                    ? '你是本队成员，忠臣只能投成功'
                    : '你是本队成员，请投任务票（成功或失败）'}
                </p>
                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={myQuestVote !== null}
                    className={`flex flex-1 items-center justify-center gap-1 rounded-lg py-2 font-semibold text-white transition disabled:cursor-not-allowed disabled:opacity-60 ${
                      myQuestVote === true
                        ? 'bg-emerald-700 ring-2 ring-emerald-300'
                        : 'bg-gradient-to-r from-emerald-600 to-emerald-500 hover:from-emerald-500 hover:to-emerald-400'
                    }`}
                    onClick={() => handleQuestVote(true)}
                  >
                    <span className="text-lg leading-none">✓</span> 成功
                  </button>
                  {!isGoodFaction && (
                    <button
                      type="button"
                      disabled={myQuestVote !== null}
                      className={`flex flex-1 items-center justify-center gap-1 rounded-lg py-2 font-semibold text-white transition disabled:cursor-not-allowed disabled:opacity-60 ${
                        myQuestVote === false
                          ? 'bg-red-700 ring-2 ring-red-300'
                          : 'bg-gradient-to-r from-red-600 to-red-500 hover:from-red-500 hover:to-red-400'
                      }`}
                      onClick={() => handleQuestVote(false)}
                    >
                      <span className="text-lg leading-none">✗</span> 失败
                    </button>
                  )}
                </div>
                {myQuestVote !== null && (
                  <p className="text-center text-xs text-gray-400">
                    已投「{myQuestVote ? '成功' : '失败'}」，等待其他队员…
                  </p>
                )}
              </div>
            )}

            {/* 任务结果即时提示 */}
            {questResult && (
              <div
                className={`mt-2 flex items-center justify-center gap-2 rounded-lg border p-2 ${
                  questResult.success
                    ? 'border-emerald-400 bg-emerald-400/10'
                    : 'border-red-400 bg-red-400/10'
                }`}
              >
                <span
                  className={`text-lg font-bold ${questResult.success ? 'text-emerald-600' : 'text-rose-600'}`}
                >
                  {questResult.success ? '✓' : '✗'}
                </span>
                <span className={`text-sm font-semibold ${questResult.success ? 'text-emerald-600' : 'text-rose-600'}`}>
                  第 {questResult.round} 轮任务{questResult.success ? '成功' : '失败'}
                </span>
              </div>
            )}

            {game.phase === 'ASSASSIN' && isAssassin && (
              <div className="flex flex-col gap-2">
                <p className="text-xs text-gray-400">你是刺客，选择要刺杀的目标</p>
                <div className="flex flex-wrap gap-1.5">
                  {game.players
                    .filter((p) => p.seat !== mySeat)
                    .map((p) => (
                      <button
                        key={p.seat}
                        type="button"
                        className="rounded-lg border border-red-500/50 bg-night-700 px-2 py-1 text-xs text-rose-600 hover:border-red-400"
                        onClick={() => handleAssassinate(p.seat)}
                      >
                        {p.nickname}
                      </button>
                    ))}
                </div>
              </div>
            )}

            {game.phase === 'FINISHED' && (
              <div className="flex flex-col gap-2">
                <div className="text-lg font-bold text-gold-400">
                  {game.winner === 'GOOD' ? '忠臣获胜' : '爪牙获胜'}
                </div>
                <p className="text-xs text-gray-300">
                  {gameOver?.reason?.replace(/坏人/g, '爪牙').replace(/好人/g, '忠臣')}
                </p>
                <button type="button" className="btn-primary w-full" onClick={() => navigate('/lobby')}>
                  返回大厅
                </button>
              </div>
            )}

            {!isMyTurn &&
              game.phase !== 'TEAM_VOTE' &&
              game.phase !== 'QUEST' &&
              game.phase !== 'ASSASSIN' &&
              game.phase !== 'FINISHED' && (
                <p className="text-xs text-gray-500">等待其他玩家操作…</p>
              )}

            {error && <p className="mt-2 text-xs text-rose-600">{error}</p>}
          </div>

          {/* 角色图鉴（分页） */}
          <div className="flex min-h-0 flex-1 flex-col rounded-xl border border-night-600 bg-night-800 p-3">
            <h3 className="mb-2 text-xs tracking-wider text-gray-400">角色图鉴 · 点击查看技能</h3>
            <RoleGallery myRole={myRoleKey} />
          </div>
        </div>
      </div>
    </div>
  );
}
