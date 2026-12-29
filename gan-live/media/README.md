# media — 直播媒体层

职责：OBS 推流接入 + 低延迟 WebRTC 分发。**不负责**用户/房间/评论，也不托管前端。

服务（docker compose）：

| 服务 | 镜像来源 | 端口 | 作用 |
|---|---|---|---|
| live-relay | 本目录 Dockerfile（alfg/nginx-rtmp） | 1935/tcp、8080/tcp | RTMP 接入；`exec_push` 每路起一个 ffmpeg（`-c:v copy`、AAC→Opus） |
| webrtc-relay | `./webrtc` 自定义镜像（mediamtx 1.15.2） | 127.0.0.1:8889、8189/udp | WHEP 低延迟播出，path = 房间 slug |

要点：

- 房间 slug 就是 RTMP stream name，也是 mediamtx path
- mediamtx 用 `paths: all_others: source: publisher` 支持任意房间 path；保留 `stream` 兼容旧前端
- 已移除旧的 `webrtc-audio-relay`（单路 ffmpeg 转音频）和 `hls-video-fallback`
- `docker compose up -d --build`

配置：`.env`（不入 git）需要 `RTMP_APP`、`PUBLIC_HOST` 等。
