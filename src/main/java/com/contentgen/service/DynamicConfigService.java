package com.contentgen.service;

import com.contentgen.config.BaijiaProperties;
import com.contentgen.config.BilibiliProperties;
import com.contentgen.config.DouyinProperties;
import com.contentgen.config.ToutiaoProperties;
import com.contentgen.config.WechatProperties;
import com.contentgen.config.WeiboProperties;
import com.contentgen.config.XiaohongshuProperties;
import com.contentgen.config.ZhihuProperties;
import com.contentgen.entity.SystemConfig;
import com.contentgen.module.publish.service.PythonPublishRunner;
import com.contentgen.repository.SystemConfigRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 动态配置中心。
 *
 * <p>职责：把 {@code tb_system_config} 表里的 KV 加载到内存，提供类型化访问，
 * 并把值写回到 {@code *Properties} bean 以及其他散落的运行期开关。
 *
 * <p>读取：先看内存缓存；为空则回退到 {@link Environment}（即 yml 的原始值），
 * 便于"删 DB 行即还原"。
 *
 * <p>写入：主路径由 {@code ConfigAdminController} 调 {@link #setValue(String, String)}，
 * 兜底由 {@link #poll()} 每 60 秒比对一次 MAX(updated_at) 触发 {@link #reload()}。
 */
@Slf4j
@Service
public class DynamicConfigService {

    private final SystemConfigRepository repo;
    private final Environment environment;
    private final PythonPublishRunner pythonRunner;

    private final WechatProperties wechatProperties;
    private final ZhihuProperties zhihuProperties;
    private final ToutiaoProperties toutiaoProperties;
    private final XiaohongshuProperties xiaohongshuProperties;
    private final WeiboProperties weiboProperties;
    private final BaijiaProperties baijiaProperties;
    private final DouyinProperties douyinProperties;
    private final BilibiliProperties bilibiliProperties;

    private final ConcurrentMap<String, String> cache = new ConcurrentHashMap<>();
    private volatile LocalDateTime lastSeen;
    /**
     * 启动初始化阶段会从 DataInitializer 触发 reload()，此时 PythonPublishRunner
     * bean 还在构造中，调用它的 refreshScriptMap 会引发循环依赖。
     * 该标志位为 true 时跳过 Python 脚本表刷新（启动后第一次 reload 即可生效）。
     */
    private volatile boolean startupPhase = true;

    @Autowired
    public DynamicConfigService(SystemConfigRepository repo,
                               Environment environment,
                               @Lazy PythonPublishRunner pythonRunner,
                               WechatProperties wechatProperties,
                               ZhihuProperties zhihuProperties,
                               ToutiaoProperties toutiaoProperties,
                               XiaohongshuProperties xiaohongshuProperties,
                               WeiboProperties weiboProperties,
                               BaijiaProperties baijiaProperties,
                               DouyinProperties douyinProperties,
                               BilibiliProperties bilibiliProperties) {
        this.repo = repo;
        this.environment = environment;
        this.pythonRunner = pythonRunner;
        this.wechatProperties = wechatProperties;
        this.zhihuProperties = zhihuProperties;
        this.toutiaoProperties = toutiaoProperties;
        this.xiaohongshuProperties = xiaohongshuProperties;
        this.weiboProperties = weiboProperties;
        this.baijiaProperties = baijiaProperties;
        this.douyinProperties = douyinProperties;
        this.bilibiliProperties = bilibiliProperties;
    }

    @PostConstruct
    public void init() {
        reload();
        // 启动阶段结束，poll() / 控制器显式 reload() 之后会真正触发 Python 脚本刷新
        this.startupPhase = false;
    }

    // ------------------- 类型化读取 -------------------

    public String getString(String key, String def) {
        String v = cache.get(key);
        if (v != null && !v.isEmpty()) return v;
        return environment.getProperty(key, def);
    }

    public int getInt(String key, int def) {
        String v = getString(key, null);
        if (v == null) return def;
        try { return Integer.parseInt(v.trim()); }
        catch (NumberFormatException e) { log.warn("配置 {} 不是整数: {}", key, v); return def; }
    }

    public double getDouble(String key, double def) {
        String v = getString(key, null);
        if (v == null) return def;
        try { return Double.parseDouble(v.trim()); }
        catch (NumberFormatException e) { log.warn("配置 {} 不是浮点数: {}", key, v); return def; }
    }

    public boolean getBoolean(String key, boolean def) {
        String v = getString(key, null);
        if (v == null) return def;
        return Boolean.parseBoolean(v.trim());
    }

    /** 仅查 DB（不查 yml 兜底），用于 admin 接口。 */
    public Optional<SystemConfig> findRow(String key) {
        return repo.findByConfigKey(key);
    }

    // ------------------- 写入 -------------------

    /** 更新内存缓存 + 持久化 + 同步到对应 bean。供 Controller 调用。 */
    public SystemConfig updateAndPersist(String key, String value) {
        SystemConfig row = repo.findByConfigKey(key).orElseThrow(
            () -> new IllegalArgumentException("未知的 configKey: " + key));
        row.setValue(value);
        SystemConfig saved = repo.save(row);
        cache.put(key, value == null ? "" : value);
        applyToBeans(Map.of(key, value == null ? "" : value));
        return saved;
    }

    public void setValue(String key, String value) {
        cache.put(key, value == null ? "" : value);
    }

    // ------------------- 加载 / 轮询 -------------------

    public void reload() {
        Map<String, String> snapshot = new HashMap<>();
        List<SystemConfig> all = repo.findAll();
        for (SystemConfig c : all) {
            snapshot.put(c.getConfigKey(), c.getValue() == null ? "" : c.getValue());
        }
        cache.clear();
        cache.putAll(snapshot);
        try {
            applyToBeans(snapshot);
        } catch (Exception e) {
            log.error("应用配置到 bean 失败", e);
        }
        lastSeen = repo.findMaxUpdatedAt().orElse(LocalDateTime.now());
        log.info("DynamicConfigService 已重载 {} 条配置", snapshot.size());
    }

    @Scheduled(fixedDelay = 60_000)
    public void poll() {
        Optional<LocalDateTime> max = repo.findMaxUpdatedAt();
        if (max.isEmpty()) return;
        if (lastSeen == null || max.get().isAfter(lastSeen)) {
            log.info("检测到配置变更，自动重载");
            reload();
        }
    }

    // ------------------- 应用到 *Properties / 其他 -------------------

    private void applyToBeans(Map<String, String> m) {
        for (Map.Entry<String, String> e : m.entrySet()) {
            applyOne(e.getKey(), e.getValue());
        }
    }

    private void applyOne(String key, String value) {
        if (key == null) return;
        try {
            // ---- 平台 enabled / apiBase / useSelenium ----
            if (key.startsWith("wechat.")) {
                if (key.equals("wechat.enabled"))    wechatProperties.setEnabled(parseBool(value));
                else if (key.equals("wechat.api-base")) wechatProperties.setApiBase(value);
            } else if (key.startsWith("zhihu.")) {
                if (key.equals("zhihu.enabled"))      zhihuProperties.setEnabled(parseBool(value));
                else if (key.equals("zhihu.use-selenium")) zhihuProperties.setUseSelenium(parseBool(value));
            } else if (key.equals("toutiao.enabled"))      toutiaoProperties.setEnabled(parseBool(value));
            else if (key.equals("xiaohongshu.enabled"))   xiaohongshuProperties.setEnabled(parseBool(value));
            else if (key.equals("weibo.enabled"))         weiboProperties.setEnabled(parseBool(value));
            else if (key.equals("baijia.enabled"))        baijiaProperties.setEnabled(parseBool(value));
            else if (key.equals("douyin.enabled"))        douyinProperties.setEnabled(parseBool(value));
            else if (key.equals("bilibili.enabled"))      bilibiliProperties.setEnabled(parseBool(value));

            // ---- 路径类配置：自动 mkdirs ----
            if (isPathKey(key) && value != null && !value.isEmpty()) {
                try { Files.createDirectories(Paths.get(value)); }
                catch (Exception ex) { log.warn("配置 {} 路径创建失败: {}", key, ex.getMessage()); }
            }

            // ---- publish.python.scripts-dir：触发脚本表刷新（启动阶段跳过以避免循环依赖） ----
            if (key.equals("publish.python.scripts-dir") && value != null && !value.isEmpty()
                && !startupPhase) {
                try { pythonRunner.refreshScriptMap(value); }
                catch (Exception ex) { log.warn("刷新 Python 脚本表失败: {}", ex.getMessage()); }
            }
        } catch (Exception ex) {
            log.warn("应用配置 {} 失败: {}", key, ex.getMessage());
        }
    }

    private boolean isPathKey(String key) {
        return key.equals("tts.aliyun.output-dir")
            || key.equals("media.image.local-dir")
            || key.equals("media.video.output-dir");
    }

    private static boolean parseBool(String v) {
        if (v == null) return false;
        return Boolean.parseBoolean(v.trim());
    }
}
