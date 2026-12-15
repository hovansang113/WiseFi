FROM node:22-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
COPY apps/web-teacher/package.json apps/web-teacher/package.json
COPY apps/web-student/package.json apps/web-student/package.json
RUN npm ci

COPY apps/web-student/ apps/web-student/
RUN npm run build --workspace @wisefi/web-student

FROM nginx:stable-alpine
COPY docker/frontend.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/apps/web-student/dist/ /usr/share/nginx/html/
EXPOSE 80
