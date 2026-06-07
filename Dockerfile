# ============================================================
# Stage 1: 使用 Maven 构建 Spring Boot 应用
# ============================================================
FROM maven:3.9-eclipse-temurin-11 AS builder

WORKDIR /build

# 先复制依赖配置，利用 Docker 缓存层
COPY pom.xml ./
RUN mvn dependency:go-offline -B || true

# 复制源码并构建
COPY src ./src
RUN mvn clean package -DskipTests -B -q

# ============================================================
# Stage 2: 运行时 — JRE 11 + Python 3 + Chromium
# --------------------------------------------------------
# 包含 Python + Chromium 是为了支持 publish.python.enabled=true 时
# 的 Selenium 自动化发布（zhihu / weibo / xiaohongshu 等平台的
# Python 脚本依赖此栈）。
# 仅用 Java 适配器的部署可改用 eclipse-temurin:11-jre 自行减肥。
# ============================================================
FROM eclipse-temurin:11-jre

WORKDIR /app

# 安装 Python 3 + Chromium（Selenium 自动化发布依赖）
# 注意：debian-slim 没有 apt-get，需要换基础镜像
USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        python3 python3-pip \
        chromium chromium-driver \
        fonts-noto-cjk \
    && pip3 install --no-cache-dir selenium requests \
    && rm -rf /var/lib/apt/lists/*

# Chromium 默认位置（Selenium 找 CHROME_BIN）
ENV CHROME_BIN=/usr/bin/chromium \
    PYTHONUNBUFFERED=1

# 从 builder 阶段复制构建产物
COPY --from=builder /build/target/*.jar app.jar

# 应用 Docker 专用配置
COPY docker/application-docker.yml /app/application-docker.yml

# 健康检查（等待 MySQL 就绪后 Spring Boot 才能通过）
HEALTHCHECK --interval=30s --timeout=10s --retries=6 --start-period=90s \
  CMD wget -qO- http://localhost:8080/api/stats/dashboard > /dev/null 2>&1 || exit 1

EXPOSE 8080

# Spring Boot 启动：等待 MySQL + Redis 就绪，然后启动应用
ENTRYPOINT ["java", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
