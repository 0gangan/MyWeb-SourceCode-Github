import { useEffect, useState } from 'react';
import type { PlayerVO, RoleKey, VisiblePlayer, FactionKey } from '../types';
import { getRoleImage, ROLE_NAME, roleFaction } from '../utils/roles';
import { Icon } from './Ui';

const CARD_BACK = '/roles/牌背.png';

function useIsMobile() {
  const [isMobile, setIsMobile] = useState(
    () => typeof window !== 'undefined' && window.matchMedia('(max-width: 1023px)').matches,
  );
  useEffect(() => {
    const mq = window.matchMedia('(max-width: 1023px)');
    const handler = (e: MediaQueryListEvent) => setIsMobile(e.matches);
    mq.addEventListener('change', handler);
    return () => mq.removeEventListener('change', handler);
  }, []);
  return isMobile;
}

interface GameTableProps {
  players: PlayerVO[];
  leaderSeat: number;
  currentTeam: number[];
  selfUserId: number;
  questResults: (boolean | null)[];
  roundNo: number;
  phase: string;
  /** 自己的角色 */
  myRole?: RoleKey | null;
  /** 我能看到身份的其他玩家 */
  visiblePlayers?: VisiblePlayer[];
}

const PHASE_LABEL: Record<string, string> = {
  WAITING: '等待开局',
  NIGHT: '黑夜阶段',
  PROPOSE: '提名队员',
  TEAM_VOTE: '名单投票',
  QUEST: '任务执行',
  ASSASSIN: '刺杀梅林',
  FINISHED: '对局结束',
};

const PHASE_HINT: Record<string, string> = {
  WAITING: '静候烛火点亮',
  NIGHT: '闭眼，或辨认彼此',
  PROPOSE: '队长组建远征队',
  TEAM_VOTE: '圆桌表决名单',
  QUEST: '队员秘密执行任务',
  ASSASSIN: '刺客寻找梅林',
  FINISHED: '胜负已写入史册',
};

export default function GameTable({
  players,
  leaderSeat,
  currentTeam,
  selfUserId,
  questResults,
  roundNo,
  phase,
  myRole,
  visiblePlayers = [],
}: GameTableProps) {
  const n = players.length;
  const isMobile = useIsMobile();
  const cx = 50;
  const cy = 50;
  // 移动端收窄环绕半径，避免卡牌溢出屏幕
  const rx = isMobile ? 35 : 39;
  const ry = isMobile ? 32.5 : 35.5;

  const visibleMap = new Map<number, VisiblePlayer>(
    visiblePlayers.map((v) => [v.userId, v]),
  );

  // 判断某个玩家显示什么卡
  const getCard = (
    p: PlayerVO,
  ): { image: string; roleName?: string; faction: FactionKey | null; kind: 'self' | 'visible' | 'hidden' } => {
    if (p.userId === selfUserId && myRole) {
      return {
        image: getRoleImage(myRole),
        roleName: ROLE_NAME[myRole],
        faction: roleFaction(myRole),
        kind: 'self',
      };
    }
    const vp = visibleMap.get(p.userId);
    if (vp) {
      // 只知道阵营、不知具体身份的牌：爪牙牌 / 忠臣牌
      // 兼容旧后端尚未重启时返回的旧 roleName（坏人/好人）
      const evilCard = vp.roleName === '爪牙' || vp.roleName === '坏人';
      const goodCard = vp.roleName === '忠臣' || vp.roleName === '好人';
      return {
        image: evilCard
          ? '/roles/坏人.png' // 图片资源文件名保持不变
          : goodCard
            ? '/roles/好人.png'
            : getRoleImage(vp.role),
        roleName: evilCard ? '爪牙' : goodCard ? '忠臣' : vp.roleName,
        faction: vp.faction,
        kind: 'visible',
      };
    }
    return { image: CARD_BACK, faction: null, kind: 'hidden' };
  };

  const slots: (boolean | null)[] = Array.from(
    { length: Math.max(5, questResults.length) },
    (_, i) => questResults[i] ?? null,
  );

  return (
    <div className={`av-table${isMobile ? ' is-mobile' : ''}`}>
      <div className="av-table-aura" aria-hidden="true" />
      <div className="av-table-orbit" aria-hidden="true" />
      <div className="av-table-orbit is-inner" aria-hidden="true" />

      {/* 中央任务区 */}
      <div className="av-table-center">
        <div className="av-table-orb">
          <span className="av-orb-kicker">ROUND {roundNo}</span>
          <span className="av-orb-sigil" aria-hidden="true">
            <Icon name="sword" size={19} />
          </span>
          <div className="av-orb-phase">{PHASE_LABEL[phase] ?? phase}</div>
          <p className="av-orb-hint">{PHASE_HINT[phase] ?? '圆桌正在等待下一次抉择'}</p>
          <div className="av-orb-track" aria-label={`任务进度：第 ${roundNo} 轮`}>
            {slots.map((r, i) => (
              <span
                key={i}
                className={`av-orb-step${r === null ? ' is-pending' : r ? ' is-success' : ' is-fail'}${
                  i === roundNo - 1 ? ' is-current' : ''
                }`}
                title={r === null ? `第 ${i + 1} 轮 · 尚未执行` : `第 ${i + 1} 轮 · ${r ? '成功' : '失败'}`}
              >
                {r === null ? i + 1 : <Icon name={r ? 'check' : 'x'} size={12} />}
              </span>
            ))}
          </div>
        </div>
      </div>

      {/* 环绕座位（卡牌显示） */}
      {players.map((p, i) => {
        const angle = (2 * Math.PI * i) / n - Math.PI / 2;
        const x = cx + rx * Math.cos(angle);
        const y = cy + ry * Math.sin(angle);
        const isSelf = p.userId === selfUserId;
        const isLeader = p.seat === leaderSeat;
        const inTeam = currentTeam.includes(p.seat);
        const card = getCard(p);

        const frameClass =
          card.kind === 'self'
            ? 'is-self'
            : card.faction === 'GOOD'
              ? 'is-good'
              : card.faction === 'EVIL'
                ? 'is-evil'
                : 'is-hidden';

        return (
          <div
            key={p.seat}
            className={`av-table-seat${isSelf ? ' is-self' : ''}`}
            style={{ left: `${x}%`, top: `${y}%` }}
          >
            <div className={`av-table-card ${frameClass}${inTeam ? ' is-team' : ''}`}>
              <img
                src={card.image}
                alt={card.roleName ?? p.nickname}
                className="select-none"
                draggable={false}
              />
              {isLeader && (
                <span className="av-table-ribbon">
                  <Icon name="crown" size={10} />
                  队长
                </span>
              )}
              {isSelf && <span className="av-table-self">你</span>}
              {inTeam && (
                <span className="av-table-team" title="当前队员">
                  <Icon name="check" size={11} />
                </span>
              )}
            </div>
            <div className="av-table-name">{p.nickname}</div>
            {card.roleName && (
              <div
                className={`av-table-role${
                  card.faction === 'GOOD'
                    ? ' is-good'
                    : card.faction === 'EVIL'
                      ? ' is-evil'
                      : ''
                }`}
              >
                {card.roleName}
              </div>
            )}
          </div>
        );
      })}
    </div>
  );
}
