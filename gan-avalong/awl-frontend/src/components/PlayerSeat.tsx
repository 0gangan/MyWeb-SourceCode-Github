import type { PlayerVO } from '../types';

interface PlayerSeatProps {
  player: PlayerVO;
  isLeader?: boolean;
  isInTeam?: boolean;
  isSelf?: boolean;
  voteMark?: 'approve' | 'reject' | null;
}

export default function PlayerSeat({
  player,
  isLeader = false,
  isInTeam = false,
  isSelf = false,
  voteMark = null,
}: PlayerSeatProps) {
  return (
    <div
      className={`relative flex w-24 flex-col items-center gap-1 rounded-xl border p-2 transition
        ${isSelf ? 'border-gold-500 bg-night-700' : 'border-night-600 bg-night-800'}
        ${isInTeam ? 'ring-2 ring-emerald-400' : ''}`}
    >
      {isLeader && (
        <span className="absolute -top-2 left-1/2 -translate-x-1/2 rounded-full bg-gold-500 px-2 text-[10px] font-bold text-white">
          队长
        </span>
      )}
      {voteMark && (
        <span
          className={`absolute -top-2 left-1/2 -translate-x-1/2 rounded-full px-2 text-[10px] font-bold text-white
            ${voteMark === 'approve' ? 'bg-emerald-400' : 'bg-red-400'}`}
        >
          {voteMark === 'approve' ? '赞成' : '反对'}
        </span>
      )}
      <div className="flex h-10 w-10 items-center justify-center rounded-full bg-night-600 text-lg">
        {player.nickname.charAt(0)}
      </div>
      <div className="w-full truncate text-center text-xs text-gray-200">
        {player.nickname}
      </div>
      <div className="text-[10px] text-gray-400">座位 {player.seat + 1}</div>
    </div>
  );
}
