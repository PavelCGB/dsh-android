# DSH web host: the phone connects to this, not to your desktop.
FROM node:24-slim

RUN apt-get update \
 && apt-get install -y --no-install-recommends git ca-certificates \
 && rm -rf /var/lib/apt/lists/*

RUN npm install -g @deepseek-ai/dsh@0.2.2-rc.5

# Profile, sessions and credentials live in one volume.
ENV HOME=/data
VOLUME ["/data"]
EXPOSE 8080

# dsh refuses a wildcard bind (0.0.0.0), so the container's own address is used.
CMD ["sh", "-c", "exec dsh web --host \"$(hostname -i | awk '{print $1}')\" --port 8080 --no-open"]
