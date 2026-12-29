import type { Meta } from '../types';
import { Modal, Eyebrow } from './Modal';
import { Icon } from './Icons';
import { PRIORITY_ROWS, RULE_SECTIONS, SKILL_NOTES } from '../rules';
import { CardImage } from './Visuals';

export function RuleModal({
  open,
  onClose,
  meta,
}: {
  open: boolean;
  onClose: () => void;
  meta: Meta;
}) {
  return (
    <Modal open={open} onClose={onClose} className="rule-modal" labelledBy="rule-title">
      <header className="modal-head">
        <Eyebrow>THE NIGHTLY ARCHIVE · 夜间规则</Eyebrow>
        <h2 id="rule-title">在长夜结束之前，读懂这张牌桌</h2>
        <p>三到六人入席。每个人都握着一叠秘密，而能决定结局的，只有最后留下的那一张。</p>
      </header>

      <div className="rule-body">
        <div className="rule-intro-grid">
          <div className="rule-note-card">
            <span className="rule-note-card__icon"><Icon name="moon" size={20} /></span>
            <div>
              <strong>遗体少女</strong>
              <p>{meta.targetCard.note}</p>
            </div>
          </div>
          <div className="rule-note-card">
            <span className="rule-note-card__icon"><Icon name="shield" size={20} /></span>
            <div>
              <strong>最后一张，才是真正的你</strong>
              <p>手牌只剩 1 张时立即锁定为最终身份，不能主动打出，也不会被任何技能移动或查看。胜负只按这张牌判定。</p>
            </div>
          </div>
        </div>

        {RULE_SECTIONS.map((section, index) => (
          <section className="rule-section" key={section.title}>
            <div className="rule-section__title">
              <span>{String(index + 1).padStart(2, '0')}</span>
              <h3>{section.title}</h3>
            </div>
            <ul>
              {section.lines.map((line) => <li key={line}>{line}</li>)}
            </ul>
            {index === 2 && (
              <div className="priority-table">
                {PRIORITY_ROWS.map((row) => (
                  <div className="priority-row" key={row.p}>
                    <span className="priority-row__p">{row.p}</span>
                    <strong>{row.title}</strong>
                    <p>{row.text}</p>
                  </div>
                ))}
              </div>
            )}
          </section>
        ))}

        <section className="rule-section">
          <div className="rule-section__title">
            <span>04</span>
            <h3>十四张牌，十四种活下来的方式</h3>
          </div>
          <div className="rule-card-grid">
            {meta.cards.map((card) => (
              <article className="rule-card" key={card.type}>
                <div className="rule-card__art">
                  <CardImage name={card.name} image={card.image} alt={card.name} />
                </div>
                <div className="rule-card__copy">
                  <div className="rule-card__head">
                    <strong>{card.name}</strong>
                    <span>MP {card.mp} · 优先级 {card.priority}</span>
                  </div>
                  <p>{card.skill}</p>
                  <em>{card.winCondition}</em>
                </div>
              </article>
            ))}
          </div>
        </section>

        <details className="rule-details">
          <summary>技能结算细节 <span>线上牌桌如何还原面杀细节</span></summary>
          <ul>
            {SKILL_NOTES.map((note) => <li key={note}>{note}</li>)}
          </ul>
        </details>
      </div>
    </Modal>
  );
}
