# 更新日志

## [1.0.0] - 2026-06-06

### 新增

#### 后端
- AI 内容生成（多模型路由：DeepSeek / 豆包 / 腾讯 / 百度）
- 质量评估（5 维 LLM Judge + SEO + 合规）
- 审核工作流 + AI 自动重写（4 种模式）
- AI 智能体（ReAct 模式，自主调用工具）
- 8 平台发布引擎：
  - 微信公众号（开放 API + Token 自动刷新）
  - 知乎/头条/小红书/微博/百家号/抖音/B 站（Selenium）
- 数据回写（access_token 缓存 + max 防倒退）
- A/B 测试持久化（MySQL）
- TTS 语音合成（阿里云）

#### 前端
- 12 个工作台页面：仪表盘 / AI 生成 / 内容库 / 选题 / 审核 / 发布 / A/B / TTS / 智能体 / 分析 / 任务 / 收益
- Element Plus + ECharts
- 路由 + 侧边栏导航

#### 基础设施
- Docker Compose 一键部署
- CORS 配置
- 全局异常处理
- 数据修复脚本（platform 字段误填）
- 完整 Python 发布器（Selenium + 通用基类）
- 8 套 Python publisher 脚本 + cookie helper
