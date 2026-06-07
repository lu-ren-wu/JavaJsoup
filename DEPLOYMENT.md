# 部署文档

## Docker Compose（推荐）

```bash
# 1. 启动基础设施
docker compose up -d mysql redis

# 2. 启动应用（开发）
mvn spring-boot:run
cd content-gen-dashboard && npm run dev

# 3. 启动应用（生产）
docker compose up -d --build
```

## 端口分配

| 服务 | 端口 | 说明 |
|------|------|------|
| MySQL | 3307（容器→宿主） | 用户名 contentgen/root |
| Redis | 6380 | 密码可选 |
| Backend | 8080 | /api 前缀 |
| Frontend | 80/443 | Nginx |
| Python Selenium | 内嵌 | 调本地 Chrome |

## 环境变量

```bash
# .env 文件
DEEPSEEK_API_KEY=sk-xxx
MYSQL_ROOT_PASSWORD=xxx
REDIS_PASSWORD=
```

## 备份

```bash
# MySQL
docker compose exec mysql mysqldump -u root -p$MYSQL_ROOT_PASSWORD content_gen | gzip > backup_$(date +%Y%m%d).sql.gz

# Cookie 文件
tar czf cookies_backup.tar.gz runtime/cookies/
```

## 监控

```bash
# 看日志
docker compose logs -f backend

# 健康检查
curl http://localhost/api/stats/dashboard
```

## 升级

```bash
git pull
docker compose build --no-cache backend
docker compose up -d
```
