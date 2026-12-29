import type { PlayerVO } from '../types';
import { Icon } from './Ui';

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
  const initial = Array.from(player.nickname || '?')[0]?.toUpperCase();

  return (
    <div
      className={`av-seat-card${isSelf ? ' is-self' : ''}${isInTeam ? ' is-team' : ''}`}
    >
      <div className="av-seat-avatar-wrap">
        {isLeader && (
          <span className="av-seat-crown" title="房主">
            <Icon name="crown" size={12} />
          </span>
        )}
        <div className="av-seat-avatar" aria-hidden="true">
          <span>{initial}</span>
        </div>
      </div>

      <div className="av-seat-info">
        <div className="av-seat-name">{player.nickname}</div>
        <div className="av-seat-meta">
          <span>席位 {player.seat + 1}</span>
          {isSelf && <span className="av-seat-tag is-self">你</span>}
          {isLeader && <span className="av-seat-tag is-host">房主</span>}
          {isInTeam && <span className="av-seat-tag is-team">入队</span>}
          {voteMark && (
            <span className={`av-seat-tag ${voteMark === 'approve' ? 'is-good' : 'is-evil'}`}>
              {voteMark === 'approve' ? '赞成' : '反对'}
            </span>
          )}
        </div>
      </div>

      <div className="av-seat-status" aria-hidden="true">
        <span />
      </div>
    </div>
  );
}
