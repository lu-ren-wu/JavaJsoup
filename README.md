# AI 内容创作中台 (AI Content Creation Platform)

> 一个面向内容创作者和小团队的 **AI 辅助创作 SaaS 工具**。
> 不是内容农场，不是黑产，而是一个**帮人写得更快、写得更好**的生产力平台。

---

## 项目定位

### 不是什么

- ❌ 不是自动化内容农场
- ❌ 不是爬虫+洗稿+批量发布的灰产工具
- ❌ 不是绕过平台规则的黑科技

### 是什么

- ✅ **AI 辅助写作工作台** — 选题策划 → AI 生成初稿 → 人工编辑 → 多平台发布
- ✅ **内容质量工具箱** — 可读性评分、SEO 优化建议、合规检查、A/B 测试
- ✅ **团队协作中台** — 审核流、版本管理、效果追踪

### 目标用户

| 用户画像 | 典型场景 |
|---------|---------|
| 自由创作者 / 自媒体人 | 每天需要产出 3-5 篇不同平台内容，一个人忙不过来 |
| 小团队内容运营 | 3-5 人团队运营 2-3 个平台，需要效率工具 |
| 企业新媒体部门 | 合规的内容生产流水线，多人审核协作 |
| 跨境电商内容团队 | 批量生成 SEO 友好的产品内容 |

### 盈利模式

```
SaaS 订阅制（而非靠平台分成）
├── 个人版：¥49/月（基础 AI 生成 + 2 个平台发布）
├── 团队版：¥199/月（审核流 + 数据看板 + 不限平台）
└── 企业版：定制（私有部署 + API 接入 + 专属模型调优）
```

---

## 核心架构

```
┌──────────────────────────────────────────────────────┐
│                    Web Dashboard                     │
│         (Vue 3 + Element Plus + ECharts)             │
└────────────────────┬─────────────────────────────────┘
                     │ REST API
┌────────────────────▼─────────────────────────────────┐
│              Application Layer (Spring Boot)          │
├──────────────────────────────────────────────────────┤
│  ┌─────────────┐ ┌──────────┐ ┌───────────────────┐ │
│  │  选题管理    │ │ AI 生成  │ │  内容质量管理     │ │
│  │ ─────────── │ │ ──────── │ │ ────────────────  │ │
│  │ • 手动输入   │ │ • DeepSeek│ │ • AI质量评分      │ │
│  │ • 第三方API  │ │ • Prompt │ │ • SEO分析        │ │
│  │ • 热搜参考   │ │ • 模板管理│ │ • 合规检查        │ │
│  └──────┬──────┘ └────┬─────┘ └────────┬──────────┘ │
│         │             │                │             │
│  ┌──────▼─────────────▼────────────────▼──────────┐  │
│  │              审核工作流 (Review Workflow)       │  │
│  │   AI初稿 → 自动检查 → 人工审核 → 定稿 → 发布  │  │
│  └────────────────────┬───────────────────────────┘  │
│                       │                              │
│  ┌────────────────────▼───────────────────────────┐  │
│  │              发布引擎 (Publish Engine)          │  │
│  │   • 微信公众号 (浏览器自动化)                    │  │
│  │   • 知乎 (浏览器自动化)                         │  │
│  │   • 头条号 (浏览器自动化)                       │  │
│  │   • 定时发布 + 频率控制 + 账号管理              │  │
│  └────────────────────┬───────────────────────────┘  │
│                       │                              │
│  ┌────────────────────▼───────────────────────────┐  │
│  │           数据分析 (Analytics)                   │  │
│  │   • 内容效果追踪 (阅读/点赞/评论/收益)          │  │
│  │   • A/B 测试 (标题/风格/发布时间)               │  │
│  │   • ROI 看板 + 建议                            │  │
│  └────────────────────────────────────────────────┘  │
├──────────────────────────────────────────────────────┤
│              Infrastructure Layer                     │
│   Redis (缓存/队列) | MySQL (持久化) | Quartz (调度)  │
└──────────────────────────────────────────────────────┘
```

---

## 核心模块

### 1. 选题管理 (Topic Management) — 取代爬虫

不再爬取平台内容。选题来源改为：

- **手动输入** — 运营人员直接在后台输入选题关键词、方向
- **第三方数据源** — 对接新榜、百度指数等合法 API 获取热词（可选付费）
- **建议模式** — AI 根据历史内容表现，推荐下一个最佳选题

### 2. AI 内容生成 (AI Content Generation)

| 能力 | 说明 |
|------|------|
| **多风格模板** | 公众号深度文、知乎问答、小红书种草、头条资讯 |
| **Prompt 优化** | 根据历史效果自动调整生成参数 |
| **长文支持** | 支持 500-5000 字内容生成，自动分段、配图建议 |
| **改写/扩写/缩写** | 对已有内容做二次加工 |

### 3. 内容质量评估 (Content Quality) ⭐ 核心差异

这是与内容农场最关键的区别——**不追求数量，追求质量**：

```
AI 生成完成后，自动执行三道检查：

① AI 质量评分（LLM as Judge）
   └── 可读性 | 逻辑连贯性 | 信息密度 | 原创性

② SEO 分析
   └── 关键词密度 | 标题优化 | 段落结构 | 内链建议

③ 安全合规检查
   └── 敏感词 | 广告法违禁词 | AI 生成标识合规
```

**质量不达标 → 自动打回重新生成或提示人工修改。**

### 4. 审核工作流 (Review Workflow)

```
┌────────┐   ┌──────────┐   ┌────────┐   ┌───────┐   ┌────────┐
│ AI生成  │──▶│ 自动检查  │──▶│ 人工审核│──▶│ 定稿   │──▶│ 发布   │
│ 初稿    │   │ 质量/安全 │   │ 修改/确认│  │ 锁版本 │   │ 定时   │
└────────┘   └──────────┘   └────────┘   └───────┘   └────────┘
                                │
                                ▼
                            ┌────────┐
                            │ 打回重写│
                            └────────┘
```

- 支持多人协作审核
- 审核历史可追溯
- 打回时附修改意见，AI 根据反馈自动修改

### 5. 发布引擎 (Publish Engine) — 专注、合规

**不再追求 "20+ 平台"**，聚焦核心 3 个：

| 平台 | 方式 | 频率限制 |
|------|------|---------|
| 微信公众号 | 浏览器自动化 (Selenium) | 每天 1 篇（官方限制） |
| 知乎 | 浏览器自动化 | 每天 3-5 篇 |
| 头条号 | 浏览器自动化 | 每天 5-10 篇 |

关键机制：

- 每个账号配置**独立的浏览器指纹和环境**
- 随机化发布间隔（±30% 抖动）
- 自动检测平台限流/封禁信号，**异常时自动暂停**
- 发布失败告警通知

### 6. 数据分析 (Analytics)

不是简单的"展示数据"，而是**指导决策**：

- **内容效果仪表盘**：哪些主题/风格/发布时间效果最好
- **A/B 测试功能**：同一个选题生成 2 个版本，分别发布，追踪效果
- **ROI 计算器**：AI Token 成本 + 人工时间 vs 收益 = 每篇净利润
- **内容日历**：规划下一周的发布计划

---

## 技术栈

| 层 | 技术 | 说明 |
|---|------|------|
| 后端框架 | Spring Boot 2.7 | 稳定、生态成熟 |
| 数据库 | MySQL 8 + JPA | 业务数据持久化 |
| 缓存/队列 | Redis + Redisson | 缓存热点数据，可选消息队列 |
| 调度 | Quartz + Spring Schedule | 定时发布、定期分析 |
| AI | DeepSeek API | 主力模型，稳定且性价比高 |
| 前端 | Vue 3 + Element Plus + ECharts | 管理后台可视化 |
| 浏览器自动化 | Selenium (Java + Python) | 平台发布层 |
| 媒体处理 | FFmpeg | 图片裁剪、简单视频合成 |

---

## 项目结构

```
src/main/java/com/contentgen/
├── ContentGenApplication.java
│
├── config/                    # 配置
├── common/                    # 通用工具
│
├── entity/                    # 数据模型
│   ├── Content.java
│   ├── Topic.java             # 选题
│   ├── PublishRecord.java
│   └── PlatformAccount.java
│
├── repository/                # 数据访问
│
├── controller/                # API 接口
│   ├── TopicController.java
│   ├── ContentController.java
│   ├── ReviewController.java
│   ├── PublishController.java
│   └── AnalyticsController.java
│
├── module/
│   ├── topic/                 # 选题管理
│   │   ├── TopicSource.java
│   │   └── ManualTopicService.java
│   │
│   ├── content/               # 内容生成 + 质量
│   │   ├── generator/
│   │   │   ├── AiContentGenerator.java
│   │   │   └── PromptTemplate.java
│   │   ├── evaluator/
│   │   │   ├── ContentEvaluator.java       # LLM质量评分
│   │   │   ├── SeoAnalyzer.java            # SEO分析
│   │   │   └── SafetyChecker.java          # 合规检查
│   │   ├── review/
│   │   │   ├── ReviewWorkflowService.java
│   │   │   └── ReviewTask.java
│   │   └── cache/
│   │       └── ContentSimilarityCache.java
│   │
│   ├── publish/               # 发布引擎
│   │   ├── adapter/
│   │   │   ├── PublishAdapter.java
│   │   │   ├── WechatAdapter.java
│   │   │   ├── ZhihuAdapter.java
│   │   │   └── ToutiaoAdapter.java
│   │   ├── service/
│   │   ├── scheduler/
│   │   ├── filter/
│   │   └── proxy/
│   │
│   ├── analytics/             # 数据分析
│   │   ├── PerformanceTracker.java
│   │   ├── ABTestManager.java
│   │   └── RevenueAnalyzer.java
│   │
│   └── media/                 # 媒体处理(辅助)
│       └── image/
│           └── ImageMatcher.java
│
└── module/stats/              # 统计(原DataAggregation)
```

---

## 与"内容农场"方案的关键区别

| 维度 | ❌ 旧方案（内容农场） | ✅ 新方案（创作中台） |
|------|-------------------|-------------------|
| 选题 | 爬虫爬平台热榜（侵权风险） | 人工输入 + 第三方API（合法合规） |
| 内容 | AI 批量生成，无人审核 | AI 生成 → 质量评估 → 人工审核 |
| 发布 | 20+ 平台全自动，不管账号死活 | 3 个核心平台，频率受控，异常暂停 |
| 质量 | 数量优先，洗稿嫌疑 | 质量优先，有评估标准 |
| 盈利 | 平台广告分成（越来越难） | SaaS 订阅费（可持续） |
| 法律 | 高风险（侵权/违规/封号） | 低风险（人工审核 + 合规检查） |

---

## 快速开始

```bash
# 1. 启动基础设施
docker-compose up -d mysql redis

# 2. 配置 application.yml
#    - 数据库连接
#    - DeepSeek API Key
#    - 各平台账号配置

# 3. 启动后端
mvn spring-boot:run

# 4. 启动前端
cd content-gen-dashboard
npm install
npm run dev
```

---

## 配置参考

核心配置项（`application.yml`）：

```yaml
ai:
  deepseek:
    api-key: sk-xxx         # DeepSeek API 密钥
    model: deepseek-chat     # 模型
    temperature: 0.7

publish:
  platforms:
    wechat:
      enabled: true
      max-daily: 1           # 每天最多1篇
    zhihu:
      enabled: true
      max-daily: 5
    toutiao:
      enabled: true
      max-daily: 10

quality:
  evaluation:
    min-score: 7.0           # 最低质量标准(1-10)
    enable-seo: true
    enable-safety: true

review:
  require-human: true        # 是否强制人工审核
  max-retries: 3             # AI 重写最大次数
```

---

## 🐳 Docker 一键部署

项目提供完整的容器化部署方案，只需 Docker 即可在任意服务器上运行。

### 前置条件

```bash
# 安装 Docker（任选一种）
curl -fsSL https://get.docker.com | bash    # Linux
# 或从 https://www.docker.com/products/docker-desktop/ 下载安装

# 确认安装成功
docker --version
docker compose version
```

### 快速启动

```bash
# 1. 编辑环境变量（填入 DeepSeek API Key）
cp .env .env.local
# 编辑 .env.local，至少设置 DEEPSEEK_API_KEY

# 2. 构建并启动
docker compose --env-file .env.local up -d

# 3. 查看启动日志
docker compose logs -f backend

# 4. 打开浏览器访问
#    http://localhost
```

### 常用命令

```bash
# 查看所有服务状态
docker compose ps

# 查看实时日志
docker compose logs -f

# 停止服务
docker compose down

# 彻底重置（清除数据库）
docker compose down -v

# 更新代码后重新构建
docker compose build --no-cache backend
docker compose up -d
```

### 架构

```
┌─────────────┐     ┌──────────────┐     ┌──────────────┐
│   Frontend  │────▶│   Backend    │◀───▶│    MySQL     │
│   Nginx:80  │     │  Spring Boot │     │   :3306      │
│             │     │   :8080      │     └──────────────┘
└─────────────┘     │              │◀───▶┌──────────────┐
                    │              │     │    Redis     │
                    │              │     │   :6379      │
                    └──────────────┘     └──────────────┘
```

所有服务通过 `app-network` 桥接网络通信，数据持久化在 Docker 数据卷中。

---

## 免责声明

本项目是一个 **AI 辅助写作工具**，旨在帮助内容创作者提升效率和质量。使用本项目的用户应：

1. 遵守各平台的服务条款
2. 对发布的内容负全部责任
3. 确保内容不侵犯他人合法权益
4. 遵守《生成式人工智能服务管理暂行办法》等相关法规

本项目**不鼓励**任何形式的违规内容生产、侵权转载或平台规则绕过行为。

---

## License

MIT
