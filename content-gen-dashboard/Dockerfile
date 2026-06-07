# ============================================================
# Stage 1: 使用 Node 构建 Vue 前端
# ============================================================
FROM node:20-alpine AS builder

WORKDIR /build

# 缓存依赖层
COPY package.json package-lock.json* ./
RUN npm ci --only=production 2>/dev/null || npm install

# 构建
COPY . .
RUN npm run build

# ============================================================
# Stage 2: Nginx 生产部署
# ============================================================
FROM nginx:alpine

# 拷贝构建产物
COPY --from=builder /build/dist /usr/share/nginx/html

# 自定义 Nginx 配置（含 API 反向代理）
COPY docker/nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD wget -qO- http://localhost:80/ || exit 1
