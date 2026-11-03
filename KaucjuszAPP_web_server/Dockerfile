FROM node:22-alpine
LABEL org.opencontainers.image.source=https://github.com/rochmir/KaucjuszAPP
WORKDIR /app
COPY server/ server/
COPY public/ public/
ENV NODE_ENV=production PORT=8080 DATA_DIR=/data
RUN mkdir -p /data && chown node:node /data
USER node
EXPOSE 8080
VOLUME /data
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
CMD ["node","server/server.js"]
