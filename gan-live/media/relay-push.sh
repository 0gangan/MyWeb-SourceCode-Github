#!/bin/sh
# nginx-rtmp exec_push 每路推流时调用。
# 参数：$1 = RTMP app 名（模板里把 ${RTMP_APP} 渲染好后传进来）
#       $2 = 流名 = <slug>__<stream_key>
# 注意：nginx-rtmp 的 exec 子进程不继承容器环境变量，所以 app 只能靠参数传！
#   slug 用来当 mediamtx path（公开）；stream_key 只给 on_publish 校验，不进入 path
set -eu

APP="$1"
NAME="$2"
SLUG="${NAME%%__*}"

# 流名必须包含 "__"（on_publish 会先校验；这里只是兜底，防止裸流名进入 mediamtx）
if [ "$SLUG" = "$NAME" ] || [ -z "$SLUG" ]; then
    echo "relay-push: stream name must be <slug>__<stream_key>" >&2
    exit 1
fi

# -c:v copy 视频直通不转码；只把 AAC 音频转成 WebRTC 需要的 Opus；
# 推到 mediamtx 的 slug path（不带 stream_key）
# 开播探测要容忍长关键帧：OBS 关键帧间隔设成 250（30fps 下约 8.3s）时，
# 首个视频关键帧可能超过 ffmpeg 默认的 5s 探测窗口；探测只看到音频就退出，
# 结果是房间 LIVE、浏览器却一直没有流。放宽到 20s / 20MB。
# 仍建议主播把 OBS 关键帧间隔设为 1–2 秒，这样开播出画面最快。
exec /usr/local/bin/ffmpeg -loglevel warning -threads 1 \
    -analyzeduration 20000000 -probesize 20000000 \
    -i "rtmp://127.0.0.1:1935/${APP}/${NAME}" \
    -map 0:v:0 -map 0:a:0? -c:v copy -c:a libopus -b:a 128k -ar 48000 -ac 2 \
    -f rtsp -rtsp_transport tcp "rtsp://webrtc-relay:8554/${SLUG}"
