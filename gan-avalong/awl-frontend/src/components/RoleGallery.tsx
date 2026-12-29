import { useState } from 'react';
import type { RoleKey } from '../types';
import { getRoleImage, ROLE_NAME, ROLE_SKILL, FACTION_NAME, roleFaction } from '../utils/roles';
import { Icon } from './Ui';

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
  const [page, setPage] = useState(() => {
    const index = myRole ? ALL_ROLES.indexOf(myRole) : -1;
    return index >= PAGE_SIZE ? Math.floor(index / PAGE_SIZE) : 0;
  });
  const [selected, setSelected] = useState<RoleKey | null>(null);
  const totalPages = Math.ceil(ALL_ROLES.length / PAGE_SIZE);
  const start = page * PAGE_SIZE;
  const visible = ALL_ROLES.slice(start, start + PAGE_SIZE);
  const selectedFaction = selected ? roleFaction(selected) : null;

  const turnPage = (next: number) => {
    setPage(next);
    setSelected(null);
  };

  return (
    <div className="av-gallery">
      <div className="av-gallery-grid">
        {visible.map((role) => {
          const good = roleFaction(role) === 'GOOD';
          const isSelected = selected === role;
          const isMine = myRole === role;
          return (
            <button
              key={role}
              type="button"
              onClick={() => setSelected(isSelected ? null : role)}
              title={ROLE_SKILL[role]}
              aria-pressed={isSelected}
              className={`av-gallery-card${good ? ' is-good' : ' is-evil'}${isSelected ? ' is-selected' : ''}${isMine ? ' is-mine' : ''}`}
            >
              <span className="av-gallery-art">
                <img
                  src={getRoleImage(role)}
                  alt={ROLE_NAME[role]}
                  draggable={false}
                />
                {isMine && <span className="av-gallery-mine">你</span>}
              </span>
              <span className="av-gallery-name">{ROLE_NAME[role]}</span>
            </button>
          );
        })}
      </div>

      <div className={`av-gallery-detail${selected ? ' is-open' : ''}`} aria-live="polite">
        {selected && selectedFaction ? (
          <>
            <div className="av-gallery-detail-art">
              <img src={getRoleImage(selected)} alt="" draggable={false} />
            </div>
            <div className="av-gallery-detail-copy">
              <div className="av-gallery-detail-head">
                <strong>{ROLE_NAME[selected]}</strong>
                <span className={`av-faction-chip is-${selectedFaction === 'GOOD' ? 'good' : 'evil'}`}>
                  {FACTION_NAME[selectedFaction]}
                </span>
              </div>
              <p>{ROLE_SKILL[selected]}</p>
            </div>
          </>
        ) : (
          <p className="av-gallery-hint">
            <Icon name="eye" size={14} />
            点击任意牌面，查看角色技能
          </p>
        )}
      </div>

      {totalPages > 1 && (
        <div className="av-gallery-nav">
          <button
            type="button"
            className="av-gallery-arrow"
            disabled={page === 0}
            onClick={() => turnPage(page - 1)}
            aria-label="上一页角色"
          >
            <Icon name="chevron-left" size={15} />
            <span>上一页</span>
          </button>
          <span className="av-gallery-page">
            <i className={page === 0 ? 'is-on' : ''} />
            <i className={page === 1 ? 'is-on' : ''} />
            <span>{page + 1} / {totalPages}</span>
          </span>
          <button
            type="button"
            className="av-gallery-arrow"
            disabled={page >= totalPages - 1}
            onClick={() => turnPage(page + 1)}
            aria-label="下一页角色"
          >
            <span>下一页</span>
            <Icon name="chevron-right" size={15} />
          </button>
        </div>
      )}
    </div>
  );
}
