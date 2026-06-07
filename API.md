# API 文档

Base URL: `http://localhost:8080/api`
返回格式: `{ code, message, data }`

## 内容 Content

- `GET /contents` - 列表（分页 + 筛选）
- `GET /contents/{id}` - 详情
- `PUT /contents/{id}` - 更新
- `DELETE /contents/{id}` - 删除

## 生成 Generate

- `POST /generate/content?keyword=&platform=` - 基础生成
- `POST /generate/content/advanced` - 高级生成
- `POST /generate/content/template` - 模板生成
- `POST /generate/evaluate` - 质量评估
- `POST /generate/seo` - SEO 分析
- `POST /generate/safety` - 合规检查
- `GET /generate/templates` - 模板列表
- `GET /generate/options` - 平台+模板选项

## 审核 Review

- `POST /review/submit/{contentId}` - 提交审核
- `GET /review/task/{contentId}` - 任务状态
- `GET /review/pending` - 待审核
- `POST /review/approve/{contentId}` - 通过
- `POST /review/reject/{contentId}` - 打回
- `POST /review/resubmit/{contentId}` - 重新提交
- `GET /review/stats` - 统计

## 改写 Rewrite

- `POST /rewrite` - 执行重写
- `POST /rewrite/regenerate/{contentId}` - 重新生成
- `GET /rewrite/history/{contentId}` - 历史

## 发布 Publish

- `POST /publish/content?platform=&title=&content=` - 单平台
- `POST /publish/content-with-images` - 图文/视频发布
- `POST /publish/content/multi` - 多平台
- `POST /publish/schedule` - 定时发布
- `GET /publish/schedule/{taskId}` - 任务状态
- `DELETE /publish/schedule/{taskId}` - 取消
- `GET /publish/platforms` - 已支持平台

## 选题 Topic

- `GET /topics` - 列表
- `POST /topics` - 创建
- `PUT /topics/{id}` - 更新
- `DELETE /topics/{id}` - 删除
- `GET /topics/recommendations?count=5` - AI 推荐
- `POST /topics/recommendations/apply` - 应用推荐
- `GET /topics/hotwords` - 行业热词
- `GET /topics/stats` - 统计

## 统计 Stats

- `GET /stats/dashboard` - 仪表盘数据
- `GET /stats/platform/{platform}` - 单平台
- `GET /stats/platform` - 所有平台
- `GET /stats/daily?platform=&days=7` - 每日统计
- `GET /stats/top?platform=&limit=10&sortBy=view` - 热门
- `GET /stats/revenue` - 收益
- `POST /stats/fetch/all` - 手动拉取所有平台
- `POST /stats/fetch/{platform}` - 手动拉取单平台
- `GET /stats/fetch/history` - 拉取历史

## TTS 语音合成

- `POST /tts/synthesize` - 合成（text/voice/speed/volume）
- `GET /tts/voices` - 音色列表
- `GET /tts/audio?path=xxx` - 下载/播放

## A/B 测试

- `POST /abtest` - 创建（topic/platform/testType/variants）
- `GET /abtest/running` - 进行中
- `GET /abtest/list?status=` - 按状态
- `GET /abtest/{testId}` - 详情
- `POST /abtest/{testId}/variants/{index}/record` - 累加数据
- `POST /abtest/{testId}/conclude` - 结束测试
- `GET /abtest/stats` - 统计

## AI 智能体

- `POST /agent/execute` - 执行（goal/workflow/maxSteps）
- `GET /agent/executions` - 历史
- `GET /agent/workflows` - 工作流列表
