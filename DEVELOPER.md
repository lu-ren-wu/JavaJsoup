# 开发者指南

## 架构

```
Controller → Service → Repository → Entity
     ↓           ↓
   DTO/VO    工具 (Agent/评估)
                ↓
            其它 Service

Python (Selenium) ← ProcessBuilder ← PythonPublishRunner
                                ↑
                            Adapter (Java)
```

## 核心模块

```
src/main/java/com/contentgen/
├── ContentGenApplication.java
├── common/                  # 通用（Result, Exception, MQ）
├── config/                  # 配置（各平台 Properties, CORS, Quartz）
├── entity/                  # JPA 实体（Content, Topic, PublishRecord, AbTest, ...）
├── repository/              # Spring Data JPA
├── controller/              # REST Controller
└── module/
    ├── aigener/             # AI 生成 + Gateway + Prompt
    ├── content/             # Evaluator + Review
    ├── publish/             # Adapter + PythonPublishRunner + Wechat
    ├── analytics/           # PerformanceTracker + ABTestService
    ├── media/               # Image / Video / TTS
    ├── topic/               # 选题
    ├── hotspot/             # 热点（保留）
    ├── stats/               # 数据回写
    └── stats/fetcher/       # 平台数据 fetcher
```

## 扩展新平台发布

1. 写 `python/publisher/<platform>_publisher.py`（参考 `xiaohongshu_publisher.py`）
2. 写 `java/config/<Platform>Properties.java`
3. 写 `java/adapter/<Platform>Adapter.java`（参考 `XiaohongshuAdapter`）
4. 在 `PythonPublishRunner` 加分支
5. `application.yml` 加配置

## 扩展示例：接入新平台

```java
// 1. Properties
@Data @Configuration @ConfigurationProperties(prefix = "douyin")
public class DouyinProperties {
    private boolean enabled = false;
    private List<Account> accounts = new ArrayList<>();
    @Data public static class Account { ... }
}

// 2. Adapter
@Component
public class DouyinAdapter implements PublishAdapter {
    @Override public PublishResult publish(String title, String content, Map<String, Object> params) {
        // 调 pythonRunner
    }
}

// 3. PythonPublishRunner 注册
scriptMap.put("douyin", scriptsDir + "/publisher/douyin_publisher.py");

// 4. application.yml
douyin:
  enabled: false
  accounts: []
```

## 扩展 AI 工具（Agent）

在 `AgentController.invokeTool` 加新 case：

```java
case "my_new_tool": {
    String arg1 = args.path("arg1").asText();
    // 实现
    return "{\"result\": \"...\"}";
}
```

同时在 `TOOL_DESC` 加描述，让 LLM 知道这个工具。

## 数据库 schema

- `ddl-auto: update` — JPA 自动维护
- 重要表：`tb_content`, `tb_publish_record`, `tb_platform_account`, `tb_ab_test`, `tb_ab_test_variant`, `tb_rewrite_history`

## 调试

```bash
# 看慢 SQL
docker compose exec mysql mysql -u root -p$MYSQL_ROOT_PASSWORD -e "SHOW FULL PROCESSLIST;"

# 看 Redis 缓存
docker compose exec redis redis-cli KEYS "*"
```
