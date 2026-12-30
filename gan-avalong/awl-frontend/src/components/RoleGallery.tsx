import { useState } from 'react';
import type { RoleKey } from '../types';
import { getRoleImage, ROLE_NAME, ROLE_SKILL, FACTION_NAME, roleFaction } from '../utils/roles';

const ALL_ROLES: RoleKey[] = [
  'MERLIN',
  'PERCIVAL',
  'SERVANT',
  'MORGANA',
  'ASSASSIN',
  'MORDRED',
  'OBERON',
];

const PAGE_SIZE = 4;

interface RoleGalleryProps {
  /** 自己的角色，用于高亮 */
  myRole?: RoleKey | null;
}

export default function RoleGallery({ myRole }: RoleGalleryProps) {
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState<RoleKey | null>(null);
  const totalPages = Math.ceil(ALL_ROLES.length / PAGE_SIZE);
  const start = page * PAGE_SIZE;
  const visible = ALL_ROLES.slice(start, start + PAGE_SIZE);

  const selectedFaction = selected ? roleFaction(selected) : null;

  return (
    <div className="flex h-full flex-col">
      <div className="grid flex-1 grid-cols-4 gap-2">
        {visible.map((role) => {
          const good = role === 'MERLIN' || role === 'PERCIVAL' || role === 'SERVANT';
          const isSelected = selected === role;
          const isMine = myRole === role;
          return (
            <button
              key={role}
              type="button"
              onClick={() => setSelected(isSelected ? null : role)}
              title={ROLE_SKILL[role]}
              className={`flex flex-col items-center rounded-lg border p-1 text-center transition
                ${isSelected
                  ? 'border-gold-500 bg-night-700'
                  : isMine
                    ? 'border-emerald-400/70 bg-night-800'
                    : 'border-night-600 bg-night-800 hover:border-gold-400'}`}
            >
              <div
                className={`w-full overflow-hidden rounded-md border ${good ? 'border-blue-400/70' : 'border-red-400/70'}`}
              >
                <img
                  src={getRoleImage(role)}
                  alt={ROLE_NAME[role]}
                  className="w-full select-none"
                  draggable={false}
                />
              </div>
              <div className="mt-1 truncate text-[10px] text-gray-200">{ROLE_NAME[role]}</div>
              <div className={`text-[9px] ${good ? 'text-blue-600' : 'text-rose-600'}`}>
                {FACTION_NAME[good ? 'GOOD' : 'EVIL']}
              </div>
            </button>
          );
        })}
      </div>

      {/* 选中角色技能详情 */}
      {selected && selectedFaction && (
        <div className="mt-2 flex items-center gap-2 rounded-lg bg-night-900/60 p-2">
          <div className="w-10 flex-shrink-0 overflow-hidden rounded-md border border-gold-500">
            <img src={getRoleImage(selected)} alt={ROLE_NAME[selected]} className="w-full" />
          </div>
          <div className="min-w-0">
            <div className="text-xs font-bold text-gray-100">
              {ROLE_NAME[selected]}
              <span
                className={`ml-1 text-[10px] ${selectedFaction === 'GOOD' ? 'text-blue-600' : 'text-rose-600'}`}
              >
                {FACTION_NAME[selectedFaction]}
              </span>
            </div>
            <div className="text-[10px] leading-relaxed text-gray-400">
              {ROLE_SKILL[selected]}
            </div>
          </div>
        </div>
      )}

      {totalPages > 1 && (
        <div className="mt-2 flex items-center justify-center gap-3">
          <button
            type="button"
            className="btn-secondary px-2 py-1 text-xs"
            disabled={page === 0}
            onClick={() => setPage((p) => p - 1)}
          >
            ‹ 上一页
          </button>
          <span className="text-xs text-gray-400">
            {page + 1} / {totalPages}
          </span>
          <button
            type="button"
            className="btn-secondary px-2 py-1 text-xs"
            disabled={page >= totalPages - 1}
            onClick={() => setPage((p) => p + 1)}
          >
            下一页 ›
          </button>
        </div>
      )}
    </div>
  );
}

