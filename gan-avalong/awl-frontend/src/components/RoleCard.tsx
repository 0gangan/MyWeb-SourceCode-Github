import type { RoleKey, FactionKey } from '../types';
import { pickRoleImage, roleDisplayName, factionDisplayName } from '../utils/roles';

interface RoleCardProps {
  role: RoleKey;
  faction: FactionKey;
  size?: 'sm' | 'md' | 'lg';
}

const sizeCls = {
  sm: 'w-20',
  md: 'w-32',
  lg: 'w-44',
};

export default function RoleCard({ role, faction, size = 'md' }: RoleCardProps) {
  const good = faction === 'GOOD';
  return (
    <div className="flex flex-col items-center gap-2">
      <div
        className={`overflow-hidden rounded-xl border-2 ${good ? 'border-blue-400' : 'border-red-400'} ${sizeCls[size]}`}
      >
        <img
          src={pickRoleImage(role)}
          alt={roleDisplayName(role)}
          className="w-full select-none"
          draggable={false}
        />
      </div>
      <div className="text-center">
        <div className="font-semibold">{roleDisplayName(role)}</div>
        <div className={`text-xs ${good ? 'text-blue-600' : 'text-rose-600'}`}>
          {factionDisplayName(faction)}
        </div>
      </div>
    </div>
  );
}
