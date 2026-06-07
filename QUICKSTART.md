# 5 分钟快速开始

## 0. 前置依赖

- Java 11+
- Maven 3.8+
- Node.js 18+
- Docker（用于 MySQL + Redis）
- Python 3.10+（用于 Selenium 发布器）

## 1. 启动基础设施

```bash
cd e:/workspaces/workspace_vscode/javaJsoup
docker compose up -d mysql redis
```

## 2. 启动后端

```bash
mvn spring-boot:run
# 默认端口 8080，context-path /api
# 健康检查: curl http://localhost:8080/api/stats/dashboard
```

## 3. 启动前端

```bash
cd content-gen-dashboard
npm install
npm run dev
# 默认 http://localhost:3000
```

## 4. 验证

- 打开 http://localhost:3000
- 进 "AI 生成" → 填 "测试" → 选 "小红书" → 点 "开始生成"
- 等 10-30 秒，看结果

## 5. 配 cookie（可选，让发布能用）

```bash
cd src/main/python
# 小红书
python publisher/xiaohongshu_publisher.py --login default
# 浏览器打开 → 扫码 → 终端回车
```

## 6. 修数据 bug（重要！）

如果数据库里 `tb_content.platform` 字段被误填为 prompt 文本：
```bash
"D:/Program Files/MySQL/MySQL Server 9.7/bin/mysql.exe" -h localhost -P 3306 -u root -p123456 content_gen -e "
UPDATE tb_content
SET platform = 'xiaohongshu'
WHERE platform LIKE '请为%' OR LENGTH(platform) > 50;
"
```
