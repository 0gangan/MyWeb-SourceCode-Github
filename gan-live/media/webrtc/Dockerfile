# 1.15.2 包含 PR #5047（fix clippy audio when reading Opus），修复 WebRTC 播放 Opus 声卡顿
FROM bluenviron/mediamtx:1.15.2 AS mediamtx

FROM busybox:1.37

COPY --from=mediamtx /mediamtx /mediamtx
COPY mediamtx.yml.template /mediamtx.yml.template
COPY docker-entrypoint.sh /docker-entrypoint.sh

RUN chmod +x /docker-entrypoint.sh

ENTRYPOINT ["/docker-entrypoint.sh"]