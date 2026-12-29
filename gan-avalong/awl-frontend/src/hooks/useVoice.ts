import { useCallback, useEffect, useRef, useState } from 'react';
import { VoiceMesh, type WebRtcSignal } from '../webrtc/voice';
import { onMessage } from '../ws/client';

/**
 * 开麦 hook：随时可开麦，通过 WebRTC mesh 广播给房间其他玩家。
 */
export function useVoice(userId: number | undefined, playerIds: number[]) {
  const meshRef = useRef<VoiceMesh | null>(null);
  const [micOn, setMicOn] = useState(false);
  const [volume, setVolume] = useState(0);
  const [remoteIds, setRemoteIds] = useState<number[]>([]);
  const [error, setError] = useState('');

  // 注册 WebRTC 信令监听（offer/answer/ice）
  useEffect(() => {
    const off = onMessage((msg) => {
      if (
        msg.type === 'WEBRTC_OFFER' ||
        msg.type === 'WEBRTC_ANSWER' ||
        msg.type === 'WEBRTC_ICE'
      ) {
        meshRef.current?.handleSignal(msg.data as WebRtcSignal);
      }
    });
    return off;
  }, []);

  const toggleMic = useCallback(async () => {
    if (!userId) return;
    // 已开麦 → 关闭
    if (meshRef.current) {
      meshRef.current.stop();
      meshRef.current = null;
      setMicOn(false);
      setVolume(0);
      setRemoteIds([]);
      return;
    }
    // 未开麦 → 开启
    const mesh = new VoiceMesh(
      (uid) => setRemoteIds((prev) => (prev.includes(uid) ? prev : [...prev, uid])),
      (lv) => setVolume(lv),
    );
    meshRef.current = mesh;
    try {
      await mesh.start(userId, playerIds);
      setMicOn(true);
      setError('');
    } catch (e) {
      setError(e instanceof Error ? e.message : '无法开启麦克风');
      meshRef.current = null;
    }
  }, [userId, playerIds]);

  // 组件卸载时清理
  useEffect(() => () => {
    meshRef.current?.stop();
  }, []);

  return { micOn, volume, remoteIds, error, toggleMic };
}
