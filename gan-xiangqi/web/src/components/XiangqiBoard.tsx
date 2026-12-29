import type {
  XiangqiGameStatus,
  XiangqiLegalMoveVO,
  XiangqiMoveVO,
  XiangqiSide,
} from '../types';
import '../xiangqi-checkmate.css';

export const XIANGQI_PIECE_LABEL: Record<string, string> = {
  K: '帅',
  A: '仕',
  B: '相',
  N: '马',
  R: '車',
  C: '炮',
  P: '兵',
  k: '将',
  a: '士',
  b: '象',
  n: '马',
  r: '車',
  c: '炮',
  p: '卒',
};

export function isRedPiece(piece: string): boolean {
  return piece === piece.toUpperCase();
}

export function pieceSide(piece: string): XiangqiSide {
  return isRedPiece(piece) ? 'RED' : 'BLACK';
}

interface XiangqiBoardProps {
  board: string[];
  legalMoves: XiangqiLegalMoveVO[];
  selected: { row: number; col: number } | null;
  sideToMove: XiangqiSide;
  status: XiangqiGameStatus;
  lastMove: XiangqiMoveVO | null;
  inCheck: boolean;
  resultReason: string | null;
  flipped: boolean;
  onPointClick: (row: number, col: number) => void;
}

const POINT_MARKS: Array<[number, number]> = [
  [2, 1], [2, 7], [7, 1], [7, 7],
  [3, 0], [3, 2], [3, 4], [3, 6], [3, 8],
  [6, 0], [6, 2], [6, 4], [6, 6], [6, 8],
];

function px(col: number): number {
  return 50 + col * 100;
}

function py(row: number): number {
  return 50 + row * 100;
}

export default function XiangqiBoard({
  board,
  legalMoves,
  selected,
  sideToMove,
  status,
  lastMove,
  inCheck,
  resultReason,
  flipped,
  onPointClick,
}: XiangqiBoardProps) {
  const toDisplay = (row: number, col: number) => ({
    row: flipped ? 9 - row : row,
    col: flipped ? 8 - col : col,
  });
  const positionStyle = (row: number, col: number) => ({
    left: `${5.5556 + col * 11.1111}%`,
    top: `${5 + row * 10}%`,
  });
  const keyOf = (row: number, col: number) => `${row}-${col}`;
  const selectedTargets = selected
    ? legalMoves.filter((m) => m.fromRow === selected.row && m.fromCol === selected.col)
    : [];
  const targetByPoint = new Map(
    selectedTargets.map((m) => [keyOf(m.toRow, m.toCol), m] as const),
  );

  const lastPoints = new Set<string>();
  if (lastMove) {
    lastPoints.add(keyOf(lastMove.fromRow, lastMove.fromCol));
    lastPoints.add(keyOf(lastMove.toRow, lastMove.toCol));
  }

  const playing = status === 'PLAYING';
  const showCheckmate = !playing && resultReason === '将死';
  const general = sideToMove === 'RED' ? 'K' : 'k';
  const checkPoint = (() => {
    if (!playing || !inCheck) return null;
    for (let r = 0; r < 10; r++) {
      for (let c = 0; c < 9; c++) {
        if (board[r]?.[c] === general) return keyOf(r, c);
      }
    }
    return null;
  })();

  const points: Array<{ row: number; col: number; piece: string }> = [];
  for (let row = 0; row < 10; row++) {
    for (let col = 0; col < 9; col++) {
      const p = board[row]?.[col] ?? '0';
      points.push({ row, col, piece: p === '.' ? '0' : p });
    }
  }

  return (
    <div className="xq-board-frame">
      <div className={`xq-board ${flipped ? 'xq-board-flipped' : ''}`}>
        <svg className="xq-board-svg" viewBox="0 0 900 1000" role="img" aria-label="中国象棋棋盘">
          <rect x="34" y="34" width="832" height="932" rx="10" className="xq-board-outer" />
          <rect x="47" y="47" width="806" height="906" rx="4" className="xq-board-inner" />
          {Array.from({ length: 10 }, (_, r) => (
            <line
              key={`h-${r}`}
              x1={px(0)}
              y1={py(r)}
              x2={px(8)}
              y2={py(r)}
              className="xq-board-line"
            />
          ))}
          {Array.from({ length: 9 }, (_, c) => {
            if (c === 0 || c === 8) {
              return (
                <line
                  key={`v-${c}`}
                  x1={px(c)}
                  y1={py(0)}
                  x2={px(c)}
                  y2={py(9)}
                  className="xq-board-line"
                />
              );
            }
            return (
              <g key={`v-${c}`}>
                <line x1={px(c)} y1={py(0)} x2={px(c)} y2={py(4)} className="xq-board-line" />
                <line x1={px(c)} y1={py(5)} x2={px(c)} y2={py(9)} className="xq-board-line" />
              </g>
            );
          })}
          <line x1={px(3)} y1={py(0)} x2={px(5)} y2={py(2)} className="xq-board-diagonal" />
          <line x1={px(5)} y1={py(0)} x2={px(3)} y2={py(2)} className="xq-board-diagonal" />
          <line x1={px(3)} y1={py(7)} x2={px(5)} y2={py(9)} className="xq-board-diagonal" />
          <line x1={px(5)} y1={py(7)} x2={px(3)} y2={py(9)} className="xq-board-diagonal" />
          {POINT_MARKS.map(([r, c]) => {
            const x = px(c);
            const y = py(r);
            return (
              <g key={`mark-${r}-${c}`} className="xq-board-tick">
                {[-1, 1].flatMap((dx) =>
                  [-1, 1].map((dy) => {
                    const hx = x + dx * 9;
                    const hy = y + dy * 9;
                    const ex = x + dx * 25;
                    const ey = y + dy * 25;
                    if (ex < 50 || ex > 850 || ey < 50 || ey > 950) return null;
                    return (
                      <path
                        key={`${dx}-${dy}`}
                        d={`M ${hx + dx * 16} ${hy} H ${hx} V ${hy + dy * 16}`}
                      />
                    );
                  }),
                )}
              </g>
            );
          })}
          <text x="270" y="514" textAnchor="middle" className="xq-river-text">楚 河</text>
          <text x="630" y="514" textAnchor="middle" className="xq-river-text">汉 界</text>
        </svg>

        {lastPoints.size > 0 && (
          <div className="xq-marker-layer" aria-hidden="true">
            {[...lastPoints].map((key) => {
              const [r, c] = key.split('-').map(Number);
              const d = toDisplay(r, c);
              return (
                <span
                  key={`last-${key}`}
                  className="xq-marker xq-marker-last"
                  style={positionStyle(d.row, d.col)}
                />
              );
            })}
          </div>
        )}

        <div className="xq-piece-layer" aria-hidden="true">
          {points.filter((p) => p.piece !== '0').map(({ row, col, piece }) => {
            const d = toDisplay(row, col);
            const red = isRedPiece(piece);
            const label = XIANGQI_PIECE_LABEL[piece] ?? '?';
            const isSelected = selected?.row === row && selected?.col === col;
            return (
              <div
                key={`${row}-${col}`}
                className={[
                  'xq-piece',
                  red ? 'xq-piece-red' : 'xq-piece-black',
                  isSelected ? 'xq-piece-selected' : '',
                  checkPoint === keyOf(row, col) ? 'xq-piece-in-check' : '',
                ].filter(Boolean).join(' ')}
                style={positionStyle(d.row, d.col)}
              >
                <span>{label}</span>
              </div>
            );
          })}
        </div>

        <div className="xq-marker-layer xq-marker-layer-top" aria-hidden="true">
          {selected && (
            (() => {
              const d = toDisplay(selected.row, selected.col);
              return <span className="xq-marker xq-marker-selected" style={positionStyle(d.row, d.col)} />;
            })()
          )}
          {lastMove && (() => {
            // 每一次新落子都用 new moveNo 重新挂载，让落子涟漪重新播放。
            const d = toDisplay(lastMove.toRow, lastMove.toCol);
            return (
              <span
                key={`arrival-${lastMove.moveNo}`}
                className="xq-marker xq-marker-arrival"
                style={positionStyle(d.row, d.col)}
              />
            );
          })()}
          {[...targetByPoint.values()].map((move) => {
            const d = toDisplay(move.toRow, move.toCol);
            return (
              <span
                key={`target-${move.toRow}-${move.toCol}`}
                className={`xq-marker ${move.captured ? 'xq-marker-capture' : 'xq-marker-target'}`}
                style={positionStyle(d.row, d.col)}
              />
            );
          })}
        </div>

        {showCheckmate && (
          <div className="xq-checkmate-overlay" role="img" aria-label="绝杀">
            <img
              className="xq-checkmate-image"
              src={`${import.meta.env.BASE_URL}image/绝杀.png`}
              alt=""
              draggable={false}
            />
          </div>
        )}

        <div className="xq-point-layer">
          {points.map(({ row, col, piece }) => {
            const d = toDisplay(row, col);
            const label = piece !== '0' ? XIANGQI_PIECE_LABEL[piece] : null;
            const pieceDesc = label ? `${isRedPiece(piece) ? '红方' : '黑方'}${label}` : '空位';
            return (
              <button
                key={`${row}-${col}`}
                type="button"
                className="xq-point"
                style={positionStyle(d.row, d.col)}
                data-row={row}
                data-col={col}
                aria-label={`${pieceDesc}，第 ${row + 1} 行第 ${col + 1} 列`}
                onClick={() => onPointClick(row, col)}
              />
            );
          })}
        </div>
      </div>
    </div>
  );
}
