FROM node:22-alpine AS build
WORKDIR /app

COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
COPY apps/web-teacher/package.json apps/web-teacher/package.json
COPY apps/web-student/package.json apps/web-student/package.json
COPY packages/ui/package.json packages/ui/package.json
COPY packages/auth/package.json packages/auth/package.json
RUN corepack enable && pnpm install --frozen-lockfile

COPY apps/web-student/ apps/web-student/
COPY packages/ui/ packages/ui/
COPY packages/auth/ packages/auth/
RUN pnpm --filter @wisefi/web-student build

FROM nginx:stable-alpine
COPY docker/frontend.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/apps/web-student/dist/ /usr/share/nginx/html/
EXPOSE 80
