# AI 内容创作中台 - 项目文件清单

生成时间: 2026-06-01

---

## 一、Java 源代码 (80个)

### 1.1 应用入口
| 文件路径 | 说明 |
|----------|------|
| `ContentGenApplication.java` | Spring Boot 启动类 |

### 1.2 配置模块 (2个)
| 文件路径 | 说明 |
|----------|------|
| `config/RedisConfig.java` | Redis 配置类 |
| `config/QuartzConfig.java` | Quartz 调度配置 |

### 1.3 通用模块 (4个)
| 文件路径 | 说明 |
|----------|------|
| `common/mq/MessageProducer.java` | 消息生产者 |
| `common/mq/MessageConsumer.java` | 消息消费者 |
| `common/result/Result.java` | 统一返回结果 |
| `common/task/CustomTaskScheduler.java` | 任务调度器 |

### 1.4 实体类 (5个)
| 文件路径 | 说明 |
|----------|------|
| `entity/Content.java` | 内容实体 |
| `entity/Topic.java` | 选题实体 |
| `entity/Hotspot.java` | 热点参考(可选) |
| `entity/PublishRecord.java` | 发布记录实体 |
| `entity/PlatformAccount.java` | 平台账号实体 |

### 1.5 数据访问层 (3个)
| 文件路径 | 说明 |
|----------|------|
| `repository/ContentRepository.java` | 内容仓库 |
| `repository/TopicRepository.java` | 选题仓库 |
| `repository/PublishRecordRepository.java` | 发布记录仓库 |

### 1.6 选题管理模块 (8个) — 取代旧版爬虫
| 文件路径 | 说明 |
|----------|------|
| `module/topic/source/TopicSource.java` | 选题来源接口 |
| `module/topic/source/ManualTopicSource.java` | 手动选题(最主要方式) |
| `module/topic/source/AiRecommendSource.java` | AI选题推荐(DeepSeek) |
| `module/topic/hotword/HotWordSource.java` | 行业热词数据源接口 |
| `module/topic/hotword/BaiduIndexHotWordSource.java` | 百度指数热词(需开通API) |
| `module/topic/hotword/NewrankHotWordSource.java` | 新榜热词(覆盖微信/抖音/小红书) |
| `module/topic/hotword/HotWordService.java` | 热词聚合服务(多源合并+定时刷新) |

### 1.7 AI文案生成模块 (9个)
| 文件路径 | 说明 |
|----------|------|
| `module/aigener/gateway/AiGateway.java` | AI网关接口 |
| `module/aigener/gateway/DeepSeekAdapter.java` | DeepSeek适配器 |
| `module/aigener/gateway/TencentAdapter.java` | 腾讯元宝适配器 |
| `module/aigener/gateway/DoubaoAdapter.java` | 豆包适配器 |
| `module/aigener/gateway/BaiduAdapter.java` | 百度文心适配器 |
| `module/aigener/gateway/ModelRouter.java` | 模型路由 |
| `module/aigener/prompt/PromptTemplate.java` | 提示词模板 |
| `module/aigener/cache/ContentSimilarityCache.java` | 内容相似度缓存 |
| `module/aigener/service/ContentGeneratorService.java` | 内容生成服务 |

### 1.8 内容质量评估 (3个) ⭐ 核心模块
| 文件路径 | 说明 |
|----------|------|
| `module/content/evaluator/ContentEvaluator.java` | AI质量评分(LLM as Judge) |
| `module/content/evaluator/SeoAnalyzer.java` | SEO分析器 |
| `module/content/evaluator/SafetyChecker.java` | 安全合规检查(敏感词+广告法+AI标识) |

### 1.9 审核工作流 (1个) ⭐ 核心模块
| 文件路径 | 说明 |
|----------|------|
| `module/content/review/ReviewWorkflowService.java` | 审核工作流服务(AI→人工→发布) |

### 1.10 多媒体素材模块 (6个)
| 文件路径 | 说明 |
|----------|------|
| `module/media/image/ImageMatcher.java` | 图片匹配(含OSS上传) |
| `module/media/image/OssUploader.java` | OSS上传接口 |
| `module/media/image/oss/AliyunOssUploader.java` | 阿里云OSS实现 |
| `module/media/video/VideoGenerator.java` | 视频生成(字幕+背景音乐) |
| `module/media/tts/TtsService.java` | TTS接口 |
| `module/media/tts/AliyunTtsService.java` | 阿里云TTS实现 |

### 1.11 跨平台分发模块 (18个)
| 文件路径 | 说明 |
|----------|------|
| `module/publish/adapter/PublishAdapter.java` | 发布适配器接口(含频率控制) |
| `module/publish/adapter/WechatAdapter.java` | 微信公众号(核心平台,每日1篇) |
| `module/publish/adapter/ZhihuAdapter.java` | 知乎(核心平台,每日5篇) |
| `module/publish/adapter/TouTiaoAdapter.java` | 头条号(核心平台,每日10篇) |
| `module/publish/adapter/WeiboAdapter.java` | 微博适配器 |
| `module/publish/adapter/BaijiaAdapter.java` | 百家号适配器 |
| `module/publish/adapter/DouyinAdapter.java` | 抖音适配器 |
| `module/publish/adapter/XiaohongshuAdapter.java` | 小红书适配器 |
| `module/publish/adapter/BilibiliAdapter.java` | B站适配器 |
| `module/publish/adapter/KuaishouAdapter.java` | 快手适配器 |
| `module/publish/adapter/BaiduExperienceAdapter.java` | 百度经验适配器 |
| `module/publish/adapter/WeiboVideoAdapter.java` | 微博视频适配器 |
| `module/publish/adapter/ToutiaoArticleAdapter.java` | 头条文章适配器 |
| `module/publish/service/PublishService.java` | 发布服务(含Python脚本桥接) |
| `module/publish/service/PythonPublishRunner.java` | Python Selenium 脚本调用器 |
| `module/publish/service/PlatformHealthMonitor.java` | 平台健康监控(频率+异常) |
| `module/publish/scheduler/PublishScheduler.java` | 发布调度器 |
| `module/publish/filter/SensitiveWordFilter.java` | 敏感词过滤 |
| `module/publish/proxy/ProxyPool.java` | 代理IP池 |

### 1.12 数据分析模块 (3个) ⭐ 新增
| 文件路径 | 说明 |
|----------|------|
| `module/analytics/PerformanceTracker.java` | 内容效果追踪 |
| `module/analytics/ABTestManager.java` | A/B测试管理器 |
| `module/analytics/RevenueAnalyzer.java` | ROI收益分析 |

### 1.13 数据统计模块 (5个)
| 文件路径 | 说明 |
|----------|------|
| `module/stats/DataAggregationService.java` | 数据聚合服务 |
| `module/stats/fetcher/PlatformDataFetcher.java` | 平台数据拉取接口 |
| `module/stats/fetcher/PlatformDataFetcherRegistry.java` | 拉取注册中心 |
| `module/stats/fetcher/impl/BaijiaPlatformFetcher.java` | 百家号数据拉取 |
| `controller/StatsController.java` | 统计控制器 |

### 1.14 控制层 (7个)
| 文件路径 | 说明 |
|----------|------|
| `controller/TopicController.java` | 选题管理API（CRUD+AI推荐） |
| `controller/GenerateController.java` | 内容生成API |
| `controller/ReviewController.java` | 内容审核API（提交/通过/打回） |
| `controller/AnalyticsController.java` | 数据分析API（ROI/A/B测试/效果） |
| `controller/PublishController.java` | 内容发布API |
| `controller/StatsController.java` | 统计报表API |
| `controller/HotspotController.java` | 热点参考API |

---

## 二、Python 辅助脚本 (5个)
| 文件路径 | 说明 |
|----------|------|
| `src/main/python/common/redis_bridge.py` | Redis消息桥接层 |
| `src/main/python/crawler/zhihu_crawler.py` | 知乎选题参考(可选) |
| `src/main/python/crawler/douyin_crawler.py` | 抖音选题参考(可选) |
| `src/main/python/publisher/wechat_publisher.py` | 微信发布自动化 |
| `src/main/python/publisher/xiaohongshu_publisher.py` | 小红书发布自动化 |
| `src/main/python/requirements.txt` | Python依赖 |

---

## 三、前端 Vue.js 管理后台 (16个)
| 文件路径 | 说明 |
|----------|------|
| `content-gen-dashboard/src/main.js` | 应用入口 |
| `content-gen-dashboard/src/App.vue` | 根组件（侧边栏含审核/分析入口） |
| `content-gen-dashboard/src/router/index.js` | 路由（新增 review/analytics 路由） |
| `content-gen-dashboard/src/api/review.js` | 审核API模块 |
| `content-gen-dashboard/src/api/analytics.js` | 数据分析API模块 |
| `content-gen-dashboard/src/api/hotspot.js` | 热点API模块 |
| `content-gen-dashboard/src/api/generate.js` | 生成API模块 |
| `content-gen-dashboard/src/api/publish.js` | 发布API模块 |
| `content-gen-dashboard/src/api/stats.js` | 统计API模块 |
| `content-gen-dashboard/src/views/Dashboard.vue` | 总览仪表盘 |
| `content-gen-dashboard/src/views/KeywordConfig.vue` | 选题配置 |
| `content-gen-dashboard/src/views/ReviewTasks.vue` | 内容审核（通过/打回操作） |
| `content-gen-dashboard/src/views/AnalyticsDashboard.vue` | 数据分析（ROI看板/A/B测试） |
| `content-gen-dashboard/src/views/TaskMonitor.vue` | 任务监控 |
| `content-gen-dashboard/src/views/RevenueDashboard.vue` | 收益报表 |
| `content-gen-dashboard/package.json` / `vite.config.js` / `index.html` | 构建配置 |

---

## 四、资源配置文件
| 文件路径 | 说明 |
|----------|------|
| `pom.xml` | Maven 项目配置 |
| `src/main/resources/application.yml` | Spring Boot 配置 |
| `src/main/resources/prompt-templates/` | 提示词模板 |
| `README.md` | 项目说明文档 |

## 五、Docker 部署 (7个)
| 文件路径 | 说明 |
|----------|------|
| `docker-compose.yml` | 主编排文件（4个服务） |
| `Dockerfile` | Spring Boot 后端多阶段构建 |
| `content-gen-dashboard/Dockerfile` | Vue 前端构建 + Nginx |
| `.dockerignore` | Docker 构建排除 |
| `.env` | 环境变量模板 |
| `docker/nginx.conf` | Nginx 反向代理配置 |
| `docker/application-docker.yml` | Docker 环境 Spring 配置 |
| `docker/init.sql` | MySQL 初始化脚本 |
| `deploy.sh` | Linux/Mac 部署脚本 |
| `deploy.ps1` | Windows PowerShell 部署脚本 |

---

## 五、架构模块矩阵

| 模块 | 文件数 | 核心职责 |
|------|:------:|----------|
| 选题管理 | 4 | 人工输入 + AI推荐 → 合规的选题来源 |
| AI内容生成 | 9 | DeepSeek驱动 + 模板管理 + 缓存 |
| 内容质量 | 3 | LLM评分 + SEO分析 + 安全合规 |
| 审核工作流 | 1 | AI生成 → 自动检查 → 人工审核 → 发布 |
| 发布引擎 | 16 | 频率控制 + 健康监控 + 3核心平台 |
| 数据分析 | 3 | 效果追踪 + A/B测试 + ROI计算 |
| 数据统计 | 5 | 平台数据拉取 + 聚合看板 |
| **总计** | **~70 Java + 5 Python + 14 Vue** | |

---

## 六、与旧版的关键区别

| 维度 | ❌ 旧版(内容农场) | ✅ 新版(创作中台) |
|------|-----------------|-----------------|
| 选题 | 爬取平台热榜 | 人工输入 + AI推荐 |
| 内容 | 批量生成、无审核 | 质量评分 + 人工审核 |
| 发布 | 20+平台全自动 | 3核心平台 + 频率受控 |
| 盈利 | 平台分成 | SaaS订阅 |
| 合规 | 高风险 | 有人工回路 + 安全检查 |
