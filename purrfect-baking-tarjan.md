# 自动化内容生成系统 - 实现计划

## Context

用户希望根据 README.md 中的"自动化内容生成系统"和"系统整体架构设计"描述生成相应的代码。这是一个分布式任务调度系统，包含四个核心阶段：热点感知与关键词提取、AI文案批量生成、多媒体素材自动化处理、跨平台定时分发与数据回收。

当前目录为空（仅 README.md），需要从头构建项目。

---

## 技术栈

- **后端核心**：Java 11+ / Spring Boot 2.x
- **任务调度**：Quartz / Spring Schedule
- **消息队列**：Redis (用于生产者-消费者解耦)
- **爬虫**：Jsoup + WebMagic
- **数据库**：MySQL
- **缓存**：Redis
- **前端**：Vue.js (管理后台)
- **Python辅助**：Selenium / Requests (爬虫和发布适配)

---

## 项目结构

```
javaJsoup/
├── pom.xml
├── src/main/java/com/contentgen/
│   ├── ContentGenApplication.java
│   ├── config/                    # 配置模块
│   │   ├── RedisConfig.java
│   │   ├── QuartzConfig.java
│   │   └── AiGatewayConfig.java
│   ├── module/                    # 核心业务模块
│   │   ├── hotspot/               # 热点感知模块
│   │   │   ├── crawler/           # 爬虫
│   │   │   │   ├── HotspotCrawler.java
│   │   │   │   ├── ZhihuHotCrawler.java
│   │   │   │   ├── WeiboHotCrawler.java
│   │   │   │   └── ToutiaoHotCrawler.java
│   │   │   ├── filter/            # 去重过滤
│   │   │   │   ├── BloomFilter.java
│   │   │   │   └── KeywordExtractor.java
│   │   │   └── service/           # 热点服务
│   │   │       └── HotspotService.java
│   │   ├── aigener/               # AI文案生成模块
│   │   │   ├── gateway/           # AI网关
│   │   │   │   ├── AiGateway.java
│   │   │   │   ├── DeepSeekAdapter.java
│   │   │   │   └── ModelRouter.java
│   │   │   ├── prompt/            # 提示词管理
│   │   │   │   └── PromptTemplate.java
│   │   │   └── service/           # AI服务
│   │   │       └── ContentGeneratorService.java
│   │   ├── media/                 # 多媒体素材模块
│   │   │   ├── image/             # 图片处理
│   │   │   │   └── ImageMatcher.java
│   │   │   └── video/             # 视频生成
│   │   │       └── VideoGenerator.java
│   │   └── publish/               # 跨平台分发模块
│   │       ├── adapter/           # 发布适配器
│   │       │   ├── PublishAdapter.java
│   │       │   ├── WechatAdapter.java
│   │       │   ├── TouTiaoAdapter.java
│   │       │   └── XiaohongshuAdapter.java
│   │       ├── scheduler/         # 定时调度
│   │       │   └── PublishScheduler.java
│   │       └── service/           # 发布服务
│   │           └── PublishService.java
│   ├── common/                    # 通用模块
│   │   ├── mq/                    # 消息队列
│   │   │   ├── MessageProducer.java
│   │   │   └── MessageConsumer.java
│   │   ├── task/                  # 任务调度
│   │   │   └── TaskScheduler.java
│   │   └── result/                # 统一返回
│   │       └── Result.java
│   └── controller/                # 控制层
│       ├── HotspotController.java
│       ├── GenerateController.java
│       └── PublishController.java
├── src/main/resources/
│   ├── application.yml
│   └── prompt-templates/          # 提示词模板
│       ├── xiaohongshu.txt
│       └── zhihu.txt
└── src/test/java/                 # 测试
```

---

## 第一阶段：项目骨架 + 热点感知模块（起步选择）

### 1.1 项目骨架创建
- 创建 Maven 项目结构，编写 `pom.xml`
- 配置 Spring Boot 3.x + Redis + MySQL
- 编写基础配置文件 `application.yml`

### 1.2 热点感知模块核心组件

#### BloomFilter 去重组件
- `com.contentgen.module.hotspot.filter.BloomFilter`
- 使用 Guava 或 Redisson 实现布隆过滤器
- 对 URL 和内容指纹进行去重

#### 爬虫基类
- `com.contentgen.module.hotspot.crawler.HotspotCrawler` (抽象基类)
- 定义爬虫通用接口：`crawl()`, `parse()`, `store()`
- 支持 robots.txt 遵守、请求频率控制

#### 具体爬虫实现
- `ZhihuHotCrawler` - 知乎热榜爬虫
- `WeiboHotCrawler` - 微博热搜爬虫
- `ToutiaoHotCrawler` - 今日头条热点爬虫
- `DouyinChallengeCrawler` - 抖音挑战榜爬虫

#### 关键词提取
- `com.contentgen.module.hotspot.filter.KeywordExtractor`
- 调用腾讯云NLP或百度AI开放平台的关键词提取API
- 从热点中提炼长尾关键词簇

### 1.3 消息队列集成
- 使用 Redis 作为生产者-消费者解耦层
- 爬取的热点数据写入 Redis 队列
- 后续 AI 生成模块消费队列数据

---

## 第二阶段：AI文案生成模块

### 2.1 AI网关统一接口
- `AiGateway` 接口定义
- `DeepSeekAdapter`、`TencentAdapter`、`DoubaoAdapter` 具体实现
- `ModelRouter` 根据任务优先级进行多模型路由

### 2.2 提示词工程
- `PromptTemplate` 管理多套提示词模板
- 小红书模板：口语化、多Emoji、分段短促
- 知乎模板：理性分析、数据支撑、结构化输出

### 2.3 降本缓存
- Redis 缓存层
- 相似度超过90%时复用缓存文案

---

## 第三阶段：多媒体素材处理模块

### 3.1 自动配图
- `ImageMatcher` 接入腾讯云数据万象或Unsplash API
- 根据语义自动匹配无版权图片
- 图片本地化到 OSS

### 3.2 文生视频
- `VideoGenerator` 使用 FFmpeg 合成视频
- 文章金句 + 图片轮播 + TTS配音
- 生成15-30秒短视频

---

## 第四阶段：跨平台分发模块

### 4.1 发布适配器
- `PublishAdapter` 基类定义统一接口
- `WechatAdapter`、`TouTiaoAdapter`、`BaijiaAdapter`、`XiaohongshuAdapter`、`DouyinAdapter`
- 适配器设计模式支持20+平台

### 4.2 定时调度
- `PublishScheduler` 使用 Quartz 实现精确到秒的定时任务
- Cookie维持方案（针对无API平台）

### 4.3 账号安全
- 代理IP池管理
- 敏感词过滤模块
- 各平台违规词库

### 4.4 数据聚合
- 多线程异步拉取各平台后台数据
- 写入 MySQL
- ECharts 仪表盘展示

---

## 关键文件说明

### pom.xml 核心依赖
- spring-boot-starter-web
- spring-boot-starter-data-redis
- spring-boot-starter-quartz
- jsoup (爬虫)
- webmagic-core (爬虫框架)
- mysql-connector-java
- druid (连接池)

### application.yml 配置
- Redis 连接配置
- AI API 配置（DeepSeek 等）
- Quartz 调度配置
- 数据库配置

---

## 验证方式

1. 启动 Spring Boot 应用，访问 `/hotspot/crawl` 触发爬虫
2. 检查 Redis 中是否正确缓存关键词
3. 调用 `/generate` 接口测试 AI 文案生成
4. 查看生成的文案是否符合提示词模板要求
5. 检查定时任务是否正常调度