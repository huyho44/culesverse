# CulesVerse backend – production image.
# Build:  docker build -t culesverse-api .
# Run:    docker compose --profile app up --build   (with the database, see README)

# ---------- 1. build: install everything, generate the Prisma client, compile ----------
FROM node:24-alpine AS build
WORKDIR /app
# Prisma's query engine needs OpenSSL on Alpine
RUN apk add --no-cache openssl

COPY package.json package-lock.json ./
RUN npm ci

COPY prisma ./prisma
# "native" target = this Alpine image, so the engine matches the runtime below
RUN npx prisma generate

COPY tsconfig.json tsconfig.build.json nest-cli.json ./
COPY src ./src
RUN npm run build

# Drop dev dependencies (Nest CLI, Vitest, TypeScript...) but keep the generated client
RUN npm prune --omit=dev

# ---------- 2. runtime: only what the server needs ----------
FROM node:24-alpine AS runtime
WORKDIR /app
RUN apk add --no-cache openssl
ENV NODE_ENV=production

COPY --from=build /app/package.json ./
COPY --from=build /app/node_modules ./node_modules
COPY --from=build /app/dist ./dist
COPY --from=build /app/prisma ./prisma

# Never run as root inside the container
USER node
EXPOSE 3000
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s \
  CMD wget -qO- http://localhost:3000/api/v1/health || exit 1

# Apply pending migrations (safe to repeat), then start the API.
# Secrets (JWT_ACCESS_SECRET, FOOTBALL_API_KEY, ...) come from the environment, never from the image.
CMD ["sh", "-c", "npx prisma migrate deploy && node dist/main.js"]
