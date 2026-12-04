# syntax=docker/dockerfile:1
FROM rust:1-bookworm AS budowa
WORKDIR /app
COPY Cargo.toml Cargo.lock ./
COPY src/ src/
RUN cargo build --release --locked

# testy dymne (HTTP) przeciwko zbudowanej binarce: docker build --target testy .
FROM node:22-bookworm-slim AS testy
WORKDIR /app
COPY --from=budowa /app/target/release/kaucjuz-web /usr/local/bin/kaucjuz-web
COPY public/ public/
COPY test/ test/
ENV KAUCJUZ_SERWER=/usr/local/bin/kaucjuz-web
RUN for t in test/*.js; do echo "== $t" && node "$t" || exit 1; done

FROM debian:bookworm-slim
LABEL org.opencontainers.image.source=https://github.com/rochmir/KaucJuz
WORKDIR /app
# uid/gid 1000 jak użytkownik "node" w poprzednim obrazie – istniejący wolumen /data pozostaje zapisywalny
RUN groupadd -g 1000 kaucjuz && useradd -u 1000 -g 1000 -M kaucjuz && mkdir -p /data && chown 1000:1000 /data
COPY --from=budowa /app/target/release/kaucjuz-web /usr/local/bin/kaucjuz-web
COPY public/ public/
ENV NODE_ENV=production PORT=8080 DATA_DIR=/data PUBLIC_DIR=/app/public
USER 1000:1000
EXPOSE 8080
VOLUME /data
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD ["kaucjuz-web", "healthz"]
CMD ["kaucjuz-web"]
