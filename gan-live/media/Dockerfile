FROM alfg/nginx-rtmp:latest

RUN sed -i 's/dl-cdn.alpinelinux.org/mirrors.aliyun.com/g' /etc/apk/repositories \
    && apk add --no-cache gettext

COPY nginx/nginx.conf.template /etc/nginx/nginx.conf.template
COPY start.sh /start.sh
COPY relay-push.sh /usr/local/bin/relay-push.sh

RUN chmod +x /start.sh /usr/local/bin/relay-push.sh \
    && mkdir -p /var/www/hls \
    && chown -R nobody:nobody /var/www

CMD ["/start.sh"]
