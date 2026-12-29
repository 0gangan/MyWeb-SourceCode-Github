#!/bin/sh
set -eu

: "${PUBLIC_HOST:?PUBLIC_HOST must be set}"
: "${RTMP_APP:?RTMP_APP must be set}"

sed \
	-e "s|\${PUBLIC_HOST}|${PUBLIC_HOST}|g" \
	-e "s|\${RTMP_APP}|${RTMP_APP}|g" \
	/mediamtx.yml.template > /mediamtx.yml
exec /mediamtx /mediamtx.yml