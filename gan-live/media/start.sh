#!/bin/sh
set -eu

ENV_VARS=$(env | sed -e 's/=.*//' -e 's/^/$/g' | tr '\n' ',' | sed 's/,$//')
envsubst "$ENV_VARS" < /etc/nginx/nginx.conf.template > /etc/nginx/nginx.conf

exec nginx -g "daemon off;"