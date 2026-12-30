import { useEffect, useState } from 'react';
import type { PlayerVO, RoleKey, VisiblePlayer, FactionKey } from '../types';
import { getRoleImage, ROLE_NAME, roleFaction } from '../utils/roles';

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

// 各人数下每轮需要的队员数（下标 0=5人 … 5=10人；每行 5 轮）
const TEAM_SIZE: Record<number, number[]> = {
  5: [2, 3, 2, 3, 3],
  6: [2, 3, 4, 3, 4],
  7: [2, 3, 3, 4, 4],
  8: [3, 4, 4, 5, 5],
  9: [3, 4, 4, 5, 5],
  10: [3, 4, 4, 5, 5],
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
  const teamSizes = TEAM_SIZE[n] ?? [];
  const cx = 50;
  const cy = 50;
  // 移动端收窄环绕半径，避免卡牌溢出屏幕
  const rx = isMobile ? 34 : 40;
  const ry = isMobile ? 32 : 38;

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

  return (
    <div className="relative h-full w-full">
      {/* 右上角：各轮次所需人数表 */}
      {teamSizes.length > 0 && (
        <div className="absolute right-2 top-2 z-10 rounded-lg border border-night-600 bg-night-800/90 px-2 py-1.5">
          <div className="mb-1 text-center text-[10px] tracking-wider text-gray-400">
            各轮人数
          </div>
          <table className="text-center text-[10px]">
            <thead>
              <tr className="text-gray-400">
                <th className="px-1.5 font-normal">轮次</th>
                {teamSizes.map((_, i) => (
                  <th key={i} className="px-1.5 font-normal">{i + 1}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              <tr className="text-gold-400">
                <td className="px-1.5 text-gray-400">人数</td>
                {teamSizes.map((sz, i) => (
                  <td
                    key={i}
                    className={`px-1.5 font-semibold ${i === roundNo - 1 ? 'text-gold-400' : 'text-gray-300'}`}
                  >
                    {sz}
                  </td>
                ))}
              </tr>
            </tbody>
          </table>
        </div>
      )}

      {/* 中央任务区 */}
      <div
        className="absolute inset-0 m-auto flex flex-col items-center justify-center gap-2 rounded-full border border-night-600"
        style={{
          width: 'min(240px, 60%)',
          height: 'min(240px, 60%)',
          background: 'radial-gradient(circle at 50% 40%, rgba(255, 255, 255, 0.98), rgba(239, 246, 255, 0.94) 70%)',
          boxShadow: 'inset 0 0 60px rgba(37, 99, 235, 0.08), 0 16px 40px rgba(15, 23, 42, 0.08)',
        }}
      >
        <div className="text-[11px] tracking-widest text-gray-400">
          第 {roundNo} 轮
        </div>
        <div className="text-lg font-bold text-gold-400">
          {PHASE_LABEL[phase] ?? phase}
        </div>
        <div className="flex gap-1.5">
          {questResults.map((r, i) => (
            <span
              key={i}
              className={`flex h-7 w-7 items-center justify-center rounded-full border text-xs font-bold
                ${r === null
                  ? 'border-night-600 bg-night-700 text-gray-500'
                  : r
                    ? 'border-emerald-400 bg-emerald-400 text-emerald-950'
                    : 'border-red-400 bg-red-400 text-red-950'}`}
            >
              {r === null ? i + 1 : r ? '✓' : '✗'}
            </span>
          ))}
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

        // 卡牌边框：自己金色、识别的他人按阵营绿/红、牌背无边框
        const borderCls =
          card.kind === 'self'
            ? 'border-gold-500 shadow-[0_0_14px_rgba(37,99,235,.32)]'
            : card.faction === 'GOOD'
              ? 'border-emerald-400 shadow-[0_0_14px_rgba(16,185,129,.28)]'
              : card.faction === 'EVIL'
                ? 'border-red-400 shadow-[0_0_14px_rgba(225,29,72,.25)]'
                : 'border-transparent';

        return (
          <div
            key={p.seat}
            className="absolute flex w-[72px] -translate-x-1/2 -translate-y-1/2 flex-col items-center gap-0.5 lg:w-[100px] lg:gap-1"
            style={{ left: `${x}%`, top: `${y}%` }}
          >
            {isSelf && (
              <span className="-mb-0.5 z-10 rounded-full bg-gold-500 px-1.5 py-0.5 text-[9px] font-bold leading-3 text-white lg:px-2 lg:text-[10px]">
                我
              </span>
            )}
            <div
              className={`relative w-14 overflow-hidden rounded-md border-2 lg:w-20 ${borderCls} ${inTeam ? 'ring-2 ring-emerald-400' : ''}`}
            >
              <img
                src={card.image}
                alt={card.roleName ?? p.nickname}
                className="w-full select-none"
                draggable={false}
              />
              {isLeader && (
                <span className="absolute -right-1 -top-1 rounded bg-gold-500 px-1 py-0.5 text-[9px] font-bold leading-3 text-white">
                  队长
                </span>
              )}
            </div>
            <div className={`max-w-[72px] truncate text-[10px] lg:max-w-[100px] lg:text-xs ${isSelf ? 'text-gold-400' : 'text-gray-200'}`}>
              {p.nickname}
            </div>
            {card.roleName && (
              <div
                className={`max-w-[72px] truncate text-[9px] lg:max-w-[100px] lg:text-[11px] ${
                  card.faction === 'GOOD'
                    ? 'text-emerald-600'
                    : card.faction === 'EVIL'
                      ? 'text-rose-600'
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
