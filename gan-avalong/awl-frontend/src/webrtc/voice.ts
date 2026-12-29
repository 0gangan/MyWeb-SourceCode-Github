import { sendWebRtcSignal } from '../ws/client';

export type WebRtcSignal = {
  fromUserId: number;
  toUserId: number;
  description?: RTCSessionDescriptionInit | null;
  candidate?: RTCIceCandidateInit | null;
};

type RemoteStreamCallback = (userId: number, stream: MediaStream) => void;
type LocalVolumeCallback = (level: number) => void;

const RTC_CONFIG: RTCConfiguration = {
  iceServers: [{ urls: 'stun:stun.l.google.com:19302' }],
};

/**
 * WebRTC mesh 语音：每个开麦者与房间内其他玩家建立点对点连接，
 * 广播自己的麦克风音频（P2P，不经后端）。后端仅做信令中转。
 */
export class VoiceMesh {
  private userId: number | null = null;
  private localStream: MediaStream | null = null;
  private peers = new Map<number, RTCPeerConnection>();
  private remoteAudios = new Map<number, HTMLAudioElement>();
  private onRemoteStream?: RemoteStreamCallback;
  private onLocalVolume?: LocalVolumeCallback;
  private audioCtx: AudioContext | null = null;
  private analyser: AnalyserNode | null = null;
  private raf = 0;

  constructor(onRemoteStream?: RemoteStreamCallback, onLocalVolume?: LocalVolumeCallback) {
    this.onRemoteStream = onRemoteStream;
    this.onLocalVolume = onLocalVolume;
  }

  async start(userId: number, playerIds: number[]): Promise<void> {
    this.userId = userId;
    this.localStream = await navigator.mediaDevices.getUserMedia({
      audio: { echoCancellation: true, noiseSuppression: true },
    });
    this.setupLocalAnalyser();
    // 与房间内其他每个玩家建立点对点连接
    for (const pid of playerIds) {
      if (pid !== userId) {
        this.createPeer(pid, true);
      }
    }
  }

  stop(): void {
    this.localStream?.getTracks().forEach((t) => t.stop());
    this.localStream = null;
    this.peers.forEach((pc) => pc.close());
    this.peers.clear();
    this.remoteAudios.forEach((a) => {
      a.srcObject = null;
      a.remove();
    });
    this.remoteAudios.clear();
    if (this.raf) cancelAnimationFrame(this.raf);
    this.audioCtx?.close();
    this.audioCtx = null;
    this.analyser = null;
    this.userId = null;
  }

  handleSignal(sig: WebRtcSignal): void {
    if (sig.fromUserId === this.userId) return;
    const remoteId = sig.fromUserId;

    if (sig.description) {
      if (sig.description.type === 'offer') {
        let pc = this.peers.get(remoteId);
        if (!pc) pc = this.createPeer(remoteId, false);
        void pc.setRemoteDescription(sig.description).then(() =>
          pc.createAnswer(),
        ).then((desc) => {
          void pc.setLocalDescription(desc);
          sendWebRtcSignal('answer', {
            fromUserId: this.userId,
            toUserId: remoteId,
            description: desc,
          });
        });
      } else if (sig.description.type === 'answer') {
        const pc = this.peers.get(remoteId);
        void pc?.setRemoteDescription(sig.description);
      }
    } else if (sig.candidate) {
      const pc = this.peers.get(remoteId);
      void pc?.addIceCandidate(sig.candidate);
    }
  }

  private createPeer(remoteId: number, initiator: boolean): RTCPeerConnection {
    const pc = new RTCPeerConnection(RTC_CONFIG);
    this.peers.set(remoteId, pc);

    if (this.localStream) {
      this.localStream.getTracks().forEach((t) => pc.addTrack(t, this.localStream!));
    }

    pc.onicecandidate = (e) => {
      if (e.candidate && this.userId != null) {
        sendWebRtcSignal('ice', {
          fromUserId: this.userId,
          toUserId: remoteId,
          candidate: e.candidate.toJSON(),
        });
      }
    };

    pc.ontrack = (e) => {
      const stream = e.streams[0];
      if (stream) this.playRemote(remoteId, stream);
    };

    if (initiator && this.userId != null) {
      void pc.createOffer().then((desc) => {
        void pc.setLocalDescription(desc);
        sendWebRtcSignal('offer', {
          fromUserId: this.userId,
          toUserId: remoteId,
          description: desc,
        });
      });
    }

    return pc;
  }

  private playRemote(userId: number, stream: MediaStream): void {
    this.remoteAudios.get(userId)?.remove();
    const audio = new Audio();
    audio.srcObject = stream;
    audio.autoplay = true;
    void audio.play().catch(() => {});
    this.remoteAudios.set(userId, audio);
    this.onRemoteStream?.(userId, stream);
  }

  private setupLocalAnalyser(): void {
    if (!this.localStream) return;
    this.audioCtx = new AudioContext();
    this.analyser = this.audioCtx.createAnalyser();
    this.analyser.fftSize = 256;
    const src = this.audioCtx.createMediaStreamSource(this.localStream);
    src.connect(this.analyser);
    const data = new Uint8Array(this.analyser.frequencyBinCount);
    const loop = () => {
      this.analyser?.getByteFrequencyData(data);
      let sum = 0;
      for (let i = 0; i < data.length; i++) sum += data[i];
      const level = Math.min(100, (sum / data.length / 128) * 100);
      this.onLocalVolume?.(level);
      this.raf = requestAnimationFrame(loop);
    };
    loop();
  }
}
