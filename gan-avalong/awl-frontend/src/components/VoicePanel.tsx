import { Icon } from './Ui';

interface VoicePanelProps {
  micOn: boolean;
  volume: number;
  speakingNames: string[];
  error?: string;
  onToggleMic: () => void;
}

export default function VoicePanel({
  micOn,
  volume,
  speakingNames,
  error,
  onToggleMic,
}: VoicePanelProps) {
  return (
    <div className="av-voice">
      <button
        type="button"
        onClick={onToggleMic}
        aria-pressed={micOn}
        className={`av-voice-button${micOn ? ' is-on' : ''}`}
      >
        <span className="av-voice-icon" aria-hidden="true">
          <Icon name={micOn ? 'mic' : 'mic-off'} size={17} />
        </span>
        <span className="av-voice-copy">
          <strong>{micOn ? '麦克风已开启' : '开启麦克风'}</strong>
          <small>{micOn ? '点击关闭 · 正在收音' : '进入圆桌发言'}</small>
        </span>
        <span className="av-voice-switch" aria-hidden="true">
          <i />
        </span>
      </button>

      <div className="av-volume-row">
        <Icon name="volume" size={14} />
        <div
          className="av-volume-track"
          role="meter"
          aria-label="麦克风音量"
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={Math.max(0, Math.min(100, Math.round(volume)))}
        >
          <span style={{ width: `${Math.max(0, Math.min(100, volume))}%` }} />
        </div>
        <span className="av-volume-value">{Math.round(volume)}</span>
      </div>

      <div className="av-speaking-row">
        {speakingNames.length === 0 ? (
          <span className="av-speaking-empty">
            <i aria-hidden="true" />
            暂无玩家开麦
          </span>
        ) : (
          speakingNames.map((name) => (
            <span key={name} className="av-speaking-pill">
              <i aria-hidden="true" />
              {name}
            </span>
          ))
        )}
      </div>

      {error && <p className="av-inline-error">{error}</p>}
    </div>
  );
}
