import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { connectWs, subscribeDestination, onMessage, sendGameAction } from '../ws/client';
import { useUserStore } from '../store/useUserStore';
import { useGameStore } from '../store/useGameStore';
import { useVoice } from '../hooks/useVoice';
import GameTable from '../components/GameTable';
import RoleGallery from '../components/RoleGallery';
import RoleCard from '../components/RoleCard';
import VoicePanel from '../components/VoicePanel';
import { AmbientBackdrop, Brand, Crest, Icon } from '../components/Ui';
import type { GameVO, NightInfo, RoleKey } from '../types';
import { roleFaction } from '../utils/roles';

const PHASE_LABEL: Record<string, string> = {
  WAITING: '等待开局',
  NIGHT: '黑夜阶段',
  PROPOSE: '提名队员',
  TEAM_VOTE: '名单投票',
  QUEST: '任务执行',
  ASSASSIN: '刺杀梅林',
  FINISHED: '对局结束',
};

const TEAM_SIZE_TABLE: Record<number, number[]> = {
  5: [2, 3, 2, 3, 3],
  6: [2, 3, 4, 3, 4],
  7: [2, 3, 3, 4, 4],
  8: [3, 4, 4, 5, 5],
  9: [3, 4, 4, 5, 5],
  10: [3, 4, 4, 5, 5],
};

/** 任务记录列表 */
function TaskHistoryCards({ game }: { game: GameVO }) {
  if (!game.questHistory || game.questHistory.length === 0) {
    return (
      <div className="av-empty-inline">
        <span className="av-empty-sigil">
          <Icon name="scroll" size={18} />
        </span>
        <p>圆桌尚未写下任务记录</p>
      </div>
    );
  }
  return (
    <div className="av-quest-log">
      {game.questHistory.map((rec) => {
        const names = rec.seats
          .map((s) => game.players[s]?.nickname ?? '')
          .filter(Boolean)
          .join('、');
        return (
          <article
            key={rec.round}
            className={`av-quest-log-item${rec.success ? ' is-success' : ' is-fail'}`}
          >
            <div className="av-quest-log-head">
              <span className="av-quest-log-round">第 {rec.round} 轮</span>
              <strong>
                <Icon name={rec.success ? 'check' : 'x'} size={13} />
                {rec.success ? '成功' : '失败'}
              </strong>
            </div>
            <p className="av-quest-log-names">{names || '—'}</p>
            <div className="av-quest-log-counts">
              <span>成功 {rec.successCount}</span>
              <span>失败 {rec.failCount}</span>
            </div>
          </article>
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

  const teamSizes = game ? TEAM_SIZE_TABLE[game.players.length] ?? [] : [];
  const teamSizeNeeded = teamSizes[game?.roundNo ? game.roundNo - 1 : -1] ?? 0;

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
      <div className="av-page av-game-loading">
        <AmbientBackdrop variant="table" />
        <div className="av-loading-mark">
          <Crest />
          <span className="av-spinner" aria-hidden="true" />
        </div>
        <p>正在唤醒圆桌</p>
        <small>对局记录与身份牌即将就位</small>
      </div>
    );
  }

  const isGameOver = game.phase === 'FINISHED';
  const goodWon = game.winner === 'GOOD';
  const userInitial = Array.from(user?.username ?? '圆')[0]?.toUpperCase() ?? '圆';

  return (
    <div className="av-page av-game">
      <AmbientBackdrop variant="table" />

      <header className="av-gamebar">
        <div className="av-wrap-wide av-gamebar-inner">
          <Brand slim />
          <div className="av-gamebar-phase">
            <span className="av-gamebar-round">ROUND {game.roundNo}</span>
            <span className="av-gamebar-divider" aria-hidden="true" />
            <strong>{PHASE_LABEL[game.phase] ?? game.phase}</strong>
          </div>
          <div className="av-gamebar-right">
            <div className="av-scoreboard" aria-label="阵营任务进度">
              <span className="av-score-item is-good">
                <i aria-hidden="true" />
                忠臣
                <b>{game.goodWins}</b>
              </span>
              <span className="av-score-sep">:</span>
              <span className="av-score-item is-evil">
                <b>{game.evilWins}</b>
                爪牙
                <i aria-hidden="true" />
              </span>
            </div>
            <span className="av-user-avatar" title={user?.username}>
              {userInitial}
            </span>
          </div>
        </div>
      </header>

      <div className="av-wrap-wide av-game-layout">
        {/* 左栏：我的身份 / 远征计划 / 任务记录 */}
        <aside className="av-game-col av-game-left">
          <section className="av-game-card av-role-panel">
            <header className="av-panel-head">
              <div>
                <span className="av-section-kicker">YOUR ROLE</span>
                <h2 className="av-panel-title">我的身份</h2>
              </div>
              <span className="av-panel-rune">
                <Icon name={isGoodFaction ? 'shield' : 'eye'} size={17} />
              </span>
            </header>
            {displayRole ? (
              <RoleCard
                role={displayRole}
                faction={displayFaction ?? roleFaction(displayRole)}
              />
            ) : (
              <div className="av-empty-inline">
                <span className="av-empty-sigil">
                  <Icon name="eye" size={18} />
                </span>
                <p>身份牌还在送达圆桌…</p>
              </div>
            )}
          </section>

          <section className="av-game-card av-mission-panel">
            <header className="av-panel-head">
              <div>
                <span className="av-section-kicker">THE QUESTS</span>
                <h2 className="av-panel-title">远征计划</h2>
              </div>
              <span className="av-panel-note">{game.players.length} 席圆桌</span>
            </header>
            <div className="av-mission-list">
              {[1, 2, 3, 4, 5].map((round) => {
                const size = teamSizes[round - 1] ?? null;
                const result = game.questResults?.[round - 1] ?? null;
                const active = round === game.roundNo && !isGameOver;
                const done = result !== null;
                return (
                  <div
                    key={round}
                    className={`av-mission-row${active ? ' is-active' : ''}${done ? (result ? ' is-success' : ' is-fail') : ''}`}
                  >
                    <span className="av-mission-index">
                      {done ? (
                        <Icon name={result ? 'check' : 'x'} size={12} />
                      ) : (
                        String(round).padStart(2, '0')
                      )}
                    </span>
                    <span className="av-mission-name">
                      第 {round} 轮
                      {active && <em>进行中</em>}
                    </span>
                    <span className="av-mission-pips" aria-hidden="true">
                      {Array.from({ length: size ?? 0 }, (_, i) => (
                        <i key={i} />
                      ))}
                    </span>
                    <span className="av-mission-size">{size ? `${size} 人` : '—'}</span>
                    <span className="av-mission-state">
                      {done ? (result ? '成功' : '失败') : round === game.roundNo ? '待行' : '未至'}
                    </span>
                  </div>
                );
              })}
            </div>
          </section>

          <section className="av-game-card av-quest-panel">
            <header className="av-panel-head">
              <div>
                <span className="av-section-kicker">THE CHRONICLE</span>
                <h2 className="av-panel-title">任务记录</h2>
              </div>
              {game.questHistory && game.questHistory.length > 0 && (
                <span className="av-count-badge">{game.questHistory.length}</span>
              )}
            </header>
            <TaskHistoryCards game={game} />
          </section>
        </aside>

        {/* 中：圆桌 */}
        <main className="av-game-main">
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
        </main>

        {/* 右栏：行动 / 音声 / 图鉴 */}
        <aside className="av-game-col av-game-right">
          <section
            className={`av-game-card av-action-panel${isGameOver ? ' is-finished' : ''}${
              !isMyTurn &&
              game.phase === 'PROPOSE'
                ? ' is-waiting'
                : ''
            }`}
          >
            <header className="av-panel-head">
              <div>
                <span className="av-section-kicker">YOUR MOVE</span>
                <h2 className="av-panel-title">此刻行动</h2>
              </div>
              <span className="av-panel-rune">
                <Icon
                  name={isGameOver ? 'crown' : game.phase === 'TEAM_VOTE' ? 'users' : 'sword'}
                  size={17}
                />
              </span>
            </header>

            {isMyTurn && (
              <div className="av-action-block">
                <p className="av-action-copy">
                  你是本轮的<span>圆桌队长</span>，请从 {game.players.length} 位骑士中选出{' '}
                  <strong>{teamSizeNeeded}</strong> 位远征队员。
                </p>
                <div className="av-pick-grid" role="group" aria-label="选择远征队员">
                  {game.players.map((p) => {
                    const picked = selectedTeam.includes(p.seat);
                    return (
                      <button
                        key={p.seat}
                        type="button"
                        aria-pressed={picked}
                        onClick={() => toggleTeam(p.seat)}
                        className={`av-pick-chip${picked ? ' is-active' : ''}${
                          p.userId === user?.id ? ' is-self' : ''
                        }`}
                      >
                        <span className="av-pick-check">
                          {picked && <Icon name="check" size={11} />}
                        </span>
                        <span>{p.nickname}</span>
                        {p.seat === game.leaderSeat && (
                          <Icon name="crown" size={11} className="av-pick-crown" />
                        )}
                      </button>
                    );
                  })}
                </div>
                <div className="av-pick-foot">
                  <span>
                    已选 <strong>{selectedTeam.length}</strong> / {teamSizeNeeded}
                  </span>
                  <div className="av-pick-meter" aria-hidden="true">
                    {Array.from({ length: teamSizeNeeded }, (_, i) => (
                      <i key={i} className={i < selectedTeam.length ? 'is-on' : ''} />
                    ))}
                  </div>
                </div>
                <button
                  type="button"
                  className="av-btn av-btn-primary av-btn-wide"
                  disabled={selectedTeam.length !== teamSizeNeeded}
                  onClick={handlePropose}
                >
                  提交远征名单
                  <Icon name="arrow-right" size={16} />
                </button>
              </div>
            )}

            {game.phase === 'TEAM_VOTE' && mySeat !== null && (
              <div className="av-action-block">
                <p className="av-action-copy">
                  圆桌正在表决这份远征名单，请给出你的裁决。
                </p>
                <div className="av-name-pills">
                  {game.currentTeam.map((s) => (
                    <span key={s} className="av-name-pill">
                      <i aria-hidden="true" />
                      {game.players[s]?.nickname ?? `座位 ${s + 1}`}
                    </span>
                  ))}
                </div>
                <div className="av-choice-row">
                  <button
                    type="button"
                    disabled={myVote !== null}
                    className={`av-choice is-approve${myVote === true ? ' is-chosen' : ''}`}
                    onClick={() => handleVote(true)}
                  >
                    <Icon name="check" size={18} />
                    <span>
                      <strong>同意</strong>
                      <small>让远征队出发</small>
                    </span>
                  </button>
                  <button
                    type="button"
                    disabled={myVote !== null}
                    className={`av-choice is-reject${myVote === false ? ' is-chosen' : ''}`}
                    onClick={() => handleVote(false)}
                  >
                    <Icon name="x" size={18} />
                    <span>
                      <strong>反对</strong>
                      <small>名单需要重议</small>
                    </span>
                  </button>
                </div>
                {myVote !== null && (
                  <p className="av-waiting-note">
                    <span className="av-pulse-dot" aria-hidden="true" />
                    已投「{myVote ? '同意' : '反对'}」，静候其他骑士表决…
                  </p>
                )}
              </div>
            )}

            {game.phase === 'QUEST' && (
              <div className="av-action-block">
                {inTeam ? (
                  <>
                    <p className="av-action-copy">
                      {isGoodFaction
                        ? '你是本次远征队的一员。身为忠臣，你只能投出成功。'
                        : '你是本次远征队的一员。你可以暗中决定这次任务的结果。'}
                    </p>
                    <div className="av-choice-row">
                      <button
                        type="button"
                        disabled={myQuestVote !== null}
                        className={`av-choice is-quest-success${myQuestVote === true ? ' is-chosen' : ''}`}
                        onClick={() => handleQuestVote(true)}
                      >
                        <Icon name={isGoodFaction ? 'shield' : 'check'} size={18} />
                        <span>
                          <strong>成功</strong>
                          <small>{isGoodFaction ? '忠诚无需多言' : '执行一次成功任务'}</small>
                        </span>
                      </button>
                      {!isGoodFaction && (
                        <button
                          type="button"
                          disabled={myQuestVote !== null}
                          className={`av-choice is-quest-fail${myQuestVote === false ? ' is-chosen' : ''}`}
                          onClick={() => handleQuestVote(false)}
                        >
                          <Icon name="x" size={18} />
                          <span>
                            <strong>失败</strong>
                            <small>暗中破坏这次任务</small>
                          </span>
                        </button>
                      )}
                    </div>
                    {myQuestVote !== null && (
                      <p className="av-waiting-note">
                        <span className="av-pulse-dot" aria-hidden="true" />
                        已投「{myQuestVote ? '成功' : '失败'}」，静候其他队员…
                      </p>
                    )}
                  </>
                ) : (
                  <div className="av-waiting-box">
                    <span className="av-pulse-dot" aria-hidden="true" />
                    <p>你不在本次远征队中</p>
                    <small>队员正在迷雾之中执行任务，请等待结果。</small>
                  </div>
                )}
                {questResult && (
                  <div
                    className={`av-result-toast${questResult.success ? ' is-success' : ' is-fail'}`}
                    role="status"
                  >
                    <Icon name={questResult.success ? 'check' : 'x'} size={18} />
                    <div>
                      <strong>第 {questResult.round} 轮任务{questResult.success ? '成功' : '失败'}</strong>
                      <small>{questResult.success ? '远征队平安归来' : '远征中出现了破坏者'}</small>
                    </div>
                  </div>
                )}
              </div>
            )}

            {game.phase === 'ASSASSIN' && (
              <div className="av-action-block">
                {isAssassin ? (
                  <>
                    <p className="av-action-copy">
                      忠臣已经赢下三次任务。现在，<span>你是刺客</span>——指认梅林，便可逆转结局。
                    </p>
                    <div className="av-pick-grid av-target-grid" role="group" aria-label="选择刺杀目标">
                      {game.players
                        .filter((p) => p.seat !== mySeat)
                        .map((p) => (
                          <button
                            key={p.seat}
                            type="button"
                            className="av-target-chip"
                            onClick={() => handleAssassinate(p.seat)}
                          >
                            <span className="av-target-mark">
                              <Icon name="eye" size={12} />
                            </span>
                            <span>{p.nickname}</span>
                            <Icon name="sword" size={12} />
                          </button>
                        ))}
                    </div>
                  </>
                ) : (
                  <div className="av-waiting-box">
                    <span className="av-pulse-dot is-danger" aria-hidden="true" />
                    <p>刺客正在阴影中寻找梅林</p>
                    <small>圆桌仍屏息以待，下一步将决定王国的命运。</small>
                  </div>
                )}
              </div>
            )}

            {game.phase === 'FINISHED' && (
              <div className="av-action-block">
                <div className={`av-result-banner${goodWon ? ' is-good' : ' is-evil'}`}>
                  <span className="av-result-banner-icon">
                    <Icon name={goodWon ? 'shield' : 'sword'} size={25} />
                  </span>
                  <div>
                    <span className="av-result-banner-kicker">
                      {goodWon ? 'THE LIGHT PREVAILS' : 'THE SHADOW RULES'}
                    </span>
                    <h3>{goodWon ? '忠臣获胜' : '爪牙获胜'}</h3>
                  </div>
                </div>
                <p className="av-action-copy">
                  {gameOver?.reason?.replace(/坏人/g, '爪牙').replace(/好人/g, '忠臣') ||
                    (goodWon
                      ? '远征队守住了圆桌与亚瑟王的王国。'
                      : '阴影笼罩了王座，莫德雷德的旗帜升起。')}
                </p>
                <button
                  type="button"
                  className="av-btn av-btn-primary av-btn-wide"
                  onClick={() => navigate('/lobby')}
                >
                  返回大厅
                  <Icon name="arrow-right" size={16} />
                </button>
              </div>
            )}

            {game.phase === 'PROPOSE' && !isMyTurn && (
              <div className="av-waiting-box">
                <span className="av-pulse-dot" aria-hidden="true" />
                <p>等待圆桌队长挑选远征队员</p>
                <small>你可以先同其他玩家讨论这份名单。</small>
              </div>
            )}

            {(game.phase === 'WAITING' || game.phase === 'NIGHT') && (
              <div className="av-waiting-box">
                <span className="av-pulse-dot" aria-hidden="true" />
                <p>{game.phase === 'NIGHT' ? '夜幕正在辨认忠诚与阴影' : '圆桌正在等待骑士落座'}</p>
                <small>请留意身份牌与私密信息，准备好迎接下一轮。</small>
              </div>
            )}

            {error && (
              <p className="av-alert" role="alert">
                <Icon name="x" size={15} />
                {error}
              </p>
            )}
          </section>

          <section className="av-game-card av-voice-panel">
            <header className="av-panel-head">
              <div>
                <span className="av-section-kicker">ROUNDTABLE VOICE</span>
                <h2 className="av-panel-title">圆桌音声</h2>
              </div>
              <span className={`av-voice-live${voice.micOn ? ' is-live' : ''}`}>
                <i aria-hidden="true" />
                {voice.micOn ? '收音中' : '未开麦'}
              </span>
            </header>
            <VoicePanel
              micOn={voice.micOn}
              volume={voice.volume}
              speakingNames={speakerNames}
              error={voice.error}
              onToggleMic={voice.toggleMic}
            />
          </section>

          <section className="av-game-card av-gallery-panel">
            <header className="av-panel-head">
              <div>
                <span className="av-section-kicker">THE SEVEN ROLES</span>
                <h2 className="av-panel-title">角色图鉴</h2>
              </div>
              <span className="av-panel-note">点击查看技能</span>
            </header>
            <RoleGallery myRole={myRoleKey} />
          </section>
        </aside>
      </div>
    </div>
  );
}
