FROM node:20-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm install --legacy-peer-deps
COPY . .
RUN npm run build -- --configuration production

FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
RUN rm -rf /usr/share/nginx/html/*
COPY --from=build /app/dist /tmp/dist
RUN INDEX_DIR=$(dirname "$(find /tmp/dist -name index.html | head -n 1)") && \
    cp -r "$INDEX_DIR"/* /usr/share/nginx/html/ && \
    rm -rf /tmp/dist
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
