FROM node:20-alpine AS build
WORKDIR /app

COPY admin/package*.json ./
RUN npm ci

COPY admin/ ./

ARG VITE_APP_BASE_API=/api
ENV VITE_APP_BASE_API=${VITE_APP_BASE_API}

RUN npm run build

FROM nginx:1.25-alpine

COPY deploy/nginx/default.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
