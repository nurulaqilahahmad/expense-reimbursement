# syntax=docker/dockerfile:1

FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# Vite writes these addresses into the built files, so changing them needs a rebuild
ARG VITE_API_URL
ARG VITE_KEYCLOAK_URL
RUN test -n "$VITE_API_URL" && test -n "$VITE_KEYCLOAK_URL" && npm run build

# Caddy serves the built files. Its configuration (deploy/Caddyfile) is mounted by compose.prod.yaml
FROM caddy:2-alpine
COPY --from=build /app/dist /srv
