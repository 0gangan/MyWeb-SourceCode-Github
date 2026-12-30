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
    <div className="flex flex-col gap-2">
      <button
        type="button"
        onClick={onToggleMic}
        className={`flex items-center justify-center gap-2 rounded-lg border px-3 py-2 font-semibold transition
          ${micOn
            ? 'border-blue-400 bg-gradient-to-r from-blue-600 to-blue-500 text-white'
            : 'border-night-600 bg-night-700 text-gray-200 hover:border-gold-400'}`}
      >
        <span
          className={`h-2 w-2 rounded-full ${micOn ? 'animate-pulse bg-white' : 'bg-gray-500'}`}
        />
        {micOn ? '麦克风已开启（点击关闭）' : '开启麦克风'}
      </button>

      <div className="h-2 overflow-hidden rounded-full bg-night-900">
        <div
          className="h-full bg-gradient-to-r from-emerald-400 via-gold-400 to-red-400 transition-all duration-100"
          style={{ width: `${volume}%` }}
        />
      </div>

      <div className="flex min-h-6 flex-wrap gap-1.5">
        {speakingNames.length === 0 ? (
          <span className="text-[11px] text-gray-500">暂无玩家开麦</span>
        ) : (
          speakingNames.map((name) => (
            <span
              key={name}
              className="rounded-full border border-emerald-400 px-2 py-0.5 text-[11px] text-emerald-600"
            >
              {name}
            </span>
          ))
        )}
      </div>

      {error && <p className="text-[11px] text-rose-600">{error}</p>}
    </div>
  );
}
