package com.contentgen.config;

import com.contentgen.entity.SystemConfig;
import com.contentgen.repository.SystemConfigRepository;
import com.contentgen.service.DynamicConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 启动时把 yml 中需要手动录入的配置种入 tb_system_config。
 * 行为：仅在 configKey 不存在时插入，**绝不覆盖**用户已经改过的值。
 * 启动结束后调用 {@link DynamicConfigService#reload()} 让所有 bean 拿到最新值。
 */
@Slf4j
@Component
@Order(1)
public class DataInitializer implements CommandLineRunner {

    private final SystemConfigRepository repo;
    private final Environment environment;
    private final DynamicConfigService dynamicConfigService;

    public DataInitializer(SystemConfigRepository repo,
                           Environment environment,
                           DynamicConfigService dynamicConfigService) {
        this.repo = repo;
        this.environment = environment;
        this.dynamicConfigService = dynamicConfigService;
    }

    @Override
    public void run(String... args) {
        List<Seed> seeds = buildSeeds();
        int inserted = 0, skipped = 0;
        for (Seed s : seeds) {
            if (repo.existsByConfigKey(s.key)) { skipped++; continue; }
            String defaultValue = readEnv(s.key, s.defaultValue);
            repo.save(SystemConfig.builder()
                .configKey(s.key)
                .groupName(s.group)
                .value(defaultValue)
                .valueType(s.valueType)
                .label(s.label)
                .description(s.description)
                .registerUrl(s.registerUrl)
                .isSecret(s.isSecret)
                .sortOrder(s.sortOrder)
                .isAdvanced(s.isAdvanced)
                .build());
            inserted++;
        }
        log.info("DataInitializer: 启动种入配置完成 — 新增 {} 条, 已存在 {} 条", inserted, skipped);
        // 触发一次内存重载（即便 inserted=0 也保证 reload 在 seed 之后跑）
        dynamicConfigService.reload();
    }

    private String readEnv(String key, String fallback) {
        String v = environment.getProperty(key);
        return (v == null || v.isEmpty()) ? fallback : v;
    }

    // ============== 种子清单 ==============
    private List<Seed> buildSeeds() {
        List<Seed> s = new ArrayList<>();
        String AI = "ai";
        String PLATFORM = "platform";
        String MEDIA = "media";
        String TOPIC = "topic";
        String PUBLISH = "publish";
        String QUALITY = "quality";
        String CACHE = "contentgen";

        // ----- AI -----
        s.add(Seed.of(AI, "ai.deepseek.api-url",        "string",  "DeepSeek API 地址",  "https://api.deepseek.com/v1", false, 10, "https://platform.deepseek.com/"));
        s.add(Seed.of(AI, "ai.deepseek.api-key",        "password","DeepSeek API Key",   "",                              true,  11, "https://platform.deepseek.com/api_keys"));
        s.add(Seed.of(AI, "ai.deepseek.model",          "string",  "DeepSeek 模型",      "deepseek-chat",                 false, 12, "https://platform.deepseek.com/docs"));
        s.add(Seed.of(AI, "ai.deepseek.temperature",    "double",  "DeepSeek 温度 (0~2)",  "0.7",                           false, 13, null));
        s.add(Seed.of(AI, "ai.deepseek.max-tokens",     "int",     "DeepSeek 最大 Token", "2000",                          false, 14, null));
        s.add(Seed.of(AI, "ai.tencent.app-id",          "string",  "腾讯混元 AppId",      "your-app-id",                   false, 20, "https://console.cloud.tencent.com/hunyuan"));
        s.add(Seed.of(AI, "ai.tencent.app-key",         "password","腾讯混元 AppKey",     "your-app-key",                  true,  21, "https://console.cloud.tencent.com/hunyuan/api-key"));
        s.add(Seed.of(AI, "ai.doubao.api-url",          "string",  "豆包 API 地址",       "https://ark.cn-beijing.volces.com/api/v3", false, 30, "https://www.volcengine.com/product/ark"));
        s.add(Seed.of(AI, "ai.doubao.api-key",          "password","豆包 API Key",        "your-api-key",                  true,  31, "https://www.volcengine.com/product/ark"));
        s.add(Seed.of(AI, "ai.doubao.model",            "string",  "豆包模型",            "doubao-pro",                    false, 32, "https://www.volcengine.com/docs/82379"));
        s.add(Seed.of(AI, "ai.baidu.api-key",           "password","文心一言 API Key",    "your-api-key",                  true,  40, "https://console.bce.baidu.com/qianfan/ais/console/apiKey"));
        s.add(Seed.of(AI, "ai.baidu.secret-key",        "password","文心一言 Secret Key", "your-secret-key",               true,  41, "https://console.bce.baidu.com/qianfan/ais/console/apiKey"));

        // ----- 发布平台 -----
        s.add(Seed.of(PLATFORM, "wechat.enabled",       "boolean", "启用微信公众号",        "false", false, 100, "https://mp.weixin.qq.com/"));
        s.add(Seed.of(PLATFORM, "wechat.api-base",      "string",  "微信 API 地址",         "https://api.weixin.qq.com", false, 101, "https://developers.weixin.qq.com/doc/"));
        s.add(Seed.of(PLATFORM, "zhihu.enabled",        "boolean", "启用知乎",              "false", false, 110, "https://www.zhihu.com/creator"));
        s.add(Seed.of(PLATFORM, "zhihu.use-selenium",   "boolean", "知乎使用 Selenium",      "true",  false, 111, null));
        s.add(Seed.of(PLATFORM, "toutiao.enabled",      "boolean", "启用头条号",            "false", false, 120, "https://mp.toutiao.com/"));
        s.add(Seed.of(PLATFORM, "xiaohongshu.enabled",  "boolean", "启用小红书",            "false", false, 130, "https://creator.xiaohongshu.com/"));
        s.add(Seed.of(PLATFORM, "weibo.enabled",        "boolean", "启用微博",              "false", false, 140, "https://open.weibo.com/"));
        s.add(Seed.of(PLATFORM, "baijia.enabled",       "boolean", "启用百家号",            "false", false, 150, "https://baijiahao.baidu.com/"));
        s.add(Seed.of(PLATFORM, "douyin.enabled",       "boolean", "启用抖音",              "false", false, 160, "https://open.douyin.com/"));
        s.add(Seed.of(PLATFORM, "bilibili.enabled",     "boolean", "启用 B 站",            "false", false, 170, "https://openplatform.bilibili.com/"));

        // ----- 媒体处理 -----
        s.add(Seed.of(MEDIA, "tts.aliyun.app-key",            "password", "阿里云 TTS AppKey",       "your-app-key",          true,  10, "https://nls-portal.console.aliyun.com/"));
        s.add(Seed.of(MEDIA, "tts.aliyun.access-key-id",      "password", "阿里云 AccessKey ID",      "your-access-key-id",    true,  11, "https://ram.console.aliyun.com/manage/ak"));
        s.add(Seed.of(MEDIA, "tts.aliyun.access-key-secret",  "password", "阿里云 AccessKey Secret",  "your-access-key-secret",true,  12, "https://ram.console.aliyun.com/manage/ak"));
        s.add(Seed.of(MEDIA, "tts.aliyun.voice",              "string",   "默认音色",                  "zhimiao_emo",           false, 13, "https://help.aliyun.com/document_detail/84435.html"));
        s.add(Seed.of(MEDIA, "tts.aliyun.output-dir",         "string",   "音频输出目录",              "/data/tts-output",      false, 14, null, true));
        s.add(Seed.of(MEDIA, "tts.aliyun.api-url",            "string",   "TTS 异步接口地址",          "https://nls-gateway.cn-shanghai.aliyuncs.com/rest/v1/tts/async", false, 15, null, true));

        s.add(Seed.of(MEDIA, "media.image.oss-endpoint",      "string",   "OSS Endpoint",             "https://your-oss-endpoint.aliyuncs.com", false, 20, "https://oss.console.aliyun.com/"));
        s.add(Seed.of(MEDIA, "media.image.oss-bucket",        "string",   "OSS Bucket",               "your-bucket-name",      false, 21, "https://oss.console.aliyun.com/"));
        s.add(Seed.of(MEDIA, "media.image.oss-access-key",    "password", "OSS AccessKey",            "your-access-key",       true,  22, "https://ram.console.aliyun.com/manage/ak"));
        s.add(Seed.of(MEDIA, "media.image.oss-secret-key",    "password", "OSS SecretKey",            "your-secret-key",       true,  23, "https://ram.console.aliyun.com/manage/ak"));
        s.add(Seed.of(MEDIA, "media.image.oss.upload-enabled","boolean",  "启用 OSS 上传",            "false",                 false, 24, null));
        s.add(Seed.of(MEDIA, "media.image.local-dir",         "string",   "本地图片目录",              "/data/images",          false, 25, null, true));

        s.add(Seed.of(MEDIA, "media.video.ffmpeg-path",       "string",   "FFmpeg 路径",              "/usr/local/bin/ffmpeg", false, 30, "https://ffmpeg.org/download.html"));
        s.add(Seed.of(MEDIA, "media.video.output-dir",        "string",   "视频输出目录",              "/data/video-output",    false, 31, null, true));
        s.add(Seed.of(MEDIA, "media.video.default-duration",  "int",      "默认视频时长 (秒)",         "20",                    false, 32, null));

        // ----- 热词数据源 -----
        s.add(Seed.of(TOPIC, "topic.hotword.newrank.api-key",     "password", "新榜 API Key",     "your-newrank-api-key",     true,  10, "https://www.newrank.cn/user/identity/api"));
        s.add(Seed.of(TOPIC, "topic.hotword.newrank.api-secret",  "password", "新榜 API Secret",  "your-newrank-api-secret",  true,  11, "https://www.newrank.cn/user/identity/api"));
        s.add(Seed.of(TOPIC, "topic.hotword.newrank.enabled",     "boolean",  "启用新榜热词",     "false",                    false, 12, null));
        s.add(Seed.of(TOPIC, "topic.hotword.newrank.api-url",     "string",   "新榜 API 地址",    "https://www.newrank.cn/api", false, 13, null));
        s.add(Seed.of(TOPIC, "topic.hotword.baidu-index.api-key", "password", "百度指数 API Key", "your-baidu-index-api-key", true,  20, "https://index.baidu.com/v2/main/index.html#/api"));
        s.add(Seed.of(TOPIC, "topic.hotword.baidu-index.api-url", "string",   "百度指数 API 地址","https://openapi.baidu.com/index/v1", false, 21, null));
        s.add(Seed.of(TOPIC, "topic.hotword.baidu-index.enabled", "boolean",  "启用百度指数",     "false",                    false, 22, null));

        // ----- 发布调度（高级） -----
        s.add(Seed.of(PUBLISH, "publish.python.enabled",       "boolean", "启用 Python 发布脚本",  "false",                  false, 10, null, true));
        s.add(Seed.of(PUBLISH, "publish.python.python-path",   "string",  "Python 解释器路径",    "python",                 false, 11, "https://www.python.org/downloads/", true));
        s.add(Seed.of(PUBLISH, "publish.python.scripts-dir",   "string",  "Python 脚本根目录",    "src/main/python",        false, 12, null, true));
        s.add(Seed.of(PUBLISH, "publish.scheduler.jitter-enabled","boolean","启用发布随机抖动 (±30%)","true",                false, 20, null, true));
        s.add(Seed.of(PUBLISH, "publish.scheduler.jitter-range",  "double",  "抖动范围 (0~1)",        "0.30",                   false, 21, null, true));

        // ----- 质量与缓存 -----
        s.add(Seed.of(QUALITY, "quality.evaluation.min-score",  "double", "最低质量分 (1~10)", "7.0",  false, 10, null));
        s.add(Seed.of(CACHE,  "contentgen.cache.similarity.max-size",  "int", "相似度缓存容量", "500",  false, 10, null));
        s.add(Seed.of(CACHE,  "contentgen.cache.similarity.ttl-hours", "int", "相似度缓存 TTL (小时)", "72", false, 11, null));

        return s;
    }

    /** 种子定义。 */
    private static class Seed {
        String key, group, valueType, label, defaultValue, registerUrl, description;
        boolean isSecret, isAdvanced;
        int sortOrder;
        static Seed of(String group, String key, String valueType, String label,
                       String defaultValue, boolean isSecret, int sortOrder,
                       String registerUrl) {
            return of(group, key, valueType, label, defaultValue, isSecret, sortOrder, registerUrl, false, null);
        }
        static Seed of(String group, String key, String valueType, String label,
                       String defaultValue, boolean isSecret, int sortOrder,
                       String registerUrl, boolean isAdvanced) {
            return of(group, key, valueType, label, defaultValue, isSecret, sortOrder, registerUrl, isAdvanced, null);
        }
        static Seed of(String group, String key, String valueType, String label,
                       String defaultValue, boolean isSecret, int sortOrder,
                       String registerUrl, boolean isAdvanced, String description) {
            Seed s = new Seed();
            s.group = group; s.key = key; s.valueType = valueType; s.label = label;
            s.defaultValue = defaultValue; s.isSecret = isSecret;
            s.sortOrder = sortOrder; s.registerUrl = registerUrl; s.isAdvanced = isAdvanced;
            s.description = description;
            return s;
        }
    }
}
