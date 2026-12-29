import type { RoleKey, FactionKey } from '../types';
import {
  getRoleImage,
  roleDisplayName,
  factionDisplayName,
  ROLE_SKILL,
  roleFaction,
} from '../utils/roles';

interface RoleCardProps {
  role: RoleKey;
  faction: FactionKey;
  size?: 'sm' | 'md' | 'lg';
}

export default function RoleCard({ role, faction, size = 'md' }: RoleCardProps) {
  const good = faction === 'GOOD';
  const resolvedFaction = faction || roleFaction(role);
  const isGood = resolvedFaction === 'GOOD';
  const skill = ROLE_SKILL[role];

  return (
    <div className={`av-role-card av-role-${size}${good ? ' is-good' : ' is-evil'}`}>
      <div className="av-role-frame">
        <img
          src={getRoleImage(role)}
          alt={roleDisplayName(role)}
          className="select-none"
          draggable={false}
        />
        <span className="av-role-frame-glow" aria-hidden="true" />
      </div>
      <div className="av-role-identity">
        <span className={`av-role-faction${isGood ? ' is-good' : ' is-evil'}`}>
          <i aria-hidden="true" />
          {factionDisplayName(faction)}
        </span>
        <strong className="av-role-name">{roleDisplayName(role)}</strong>
        {skill && <p className="av-role-skill">{skill}</p>}
      </div>
    </div>
  );
}
