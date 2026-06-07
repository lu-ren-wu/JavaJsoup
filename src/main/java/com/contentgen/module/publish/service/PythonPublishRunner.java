package com.contentgen.module.publish.service;

import com.contentgen.module.publish.adapter.PublishAdapter;
import com.contentgen.service.DynamicConfigService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Python 发布脚本调用器。
 *
 * <p>各平台的命令行参数布局通过 {@link ScriptSpec} 注册，
 * 加新平台只需要在 {@link #registerSpecs()} 里加一行，不再需要改 runPublish 主体。
 */
@Slf4j
@Component
public class PythonPublishRunner {

    @Autowired
    private DynamicConfigService dynamicConfigService;

    private String pythonPath()      { return dynamicConfigService.getString("publish.python.python-path", "python"); }
    private String scriptsDir()      { return dynamicConfigService.getString("publish.python.scripts-dir", "src/main/python"); }
    private boolean redisBridge()    { return dynamicConfigService.getBoolean("publish.python.redis-bridge", true); }

    private final Map<String, String>    scriptMap = new ConcurrentHashMap<>();
    private final Map<String, ScriptSpec> specMap   = new ConcurrentHashMap<>();
    private final AtomicInteger totalInvocations = new AtomicInteger(0);
    private final AtomicInteger successCount     = new AtomicInteger(0);
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostConstruct
    public void init() {
        buildScriptMap(scriptsDir());
        registerSpecs();
        log.info("Python 发布脚本调用器初始化完成, python={}, 已注册 {} 个脚本",
                pythonPath(), scriptMap.size());
    }

    /**
     * 动态重载脚本目录。供 {@code DynamicConfigService} 在
     * {@code publish.python.scripts-dir} 变更时调用。
     */
    public void refreshScriptMap(String newScriptsDir) {
        if (newScriptsDir == null || newScriptsDir.isEmpty()) return;
        buildScriptMap(newScriptsDir);
        log.info("Python 脚本目录已重载: dir={}, 已注册 {} 个脚本",
                newScriptsDir, scriptMap.size());
    }

    private void buildScriptMap(String dir) {
        scriptMap.put("wechat",      dir + "/publisher/wechat_publisher.py");
        scriptMap.put("zhihu",       dir + "/publisher/zhihu_publisher.py");
        scriptMap.put("toutiao",     dir + "/publisher/toutiao_publisher.py");
        scriptMap.put("xiaohongshu", dir + "/publisher/xiaohongshu_publisher.py");
        scriptMap.put("weibo",       dir + "/publisher/weibo_publisher.py");
        scriptMap.put("baijia",      dir + "/publisher/baijia_publisher.py");
        scriptMap.put("douyin",      dir + "/publisher/douyin_publisher.py");
        scriptMap.put("bilibili",    dir + "/publisher/bilibili_publisher.py");
    }

    /**
     * 注册每个平台的参数构造策略。
     *
     * <p>所有平台都附加 {@code --redis}（可通过 yml 的 {@code publish.python.redis-bridge=false} 关闭），
     * 移除了原版硬编码的 {@code --no-headless}（Docker 容器没 GUI，加了反而跑不起来）。
     */
    private void registerSpecs() {
        // 微信：特殊 -- appId / appSecret / title / content 全部走命令行
        specMap.put("wechat", (title, content, params) -> {
            List<String> args = new ArrayList<>();
            args.add(nullToEmpty(params, "appId"));
            args.add(nullToEmpty(params, "appSecret"));
            args.add(title);
            args.add(content);
            return args;
        });

        // 知乎 / 微博 / 百家 / B 站：accountId + (title?) + contentFile
        specMap.put("zhihu",    simpleTextSpec(true));
        specMap.put("bilibili", simpleTextSpec(true));
        specMap.put("baijia",   simpleTextSpec(true));
        specMap.put("weibo",    simpleTextSpec(false));  // 微博只吃 accountId + contentFile
        specMap.put("toutiao",  simpleTextSpec(true));

        // 小红书：accountId + title + contentFile + N 个 imagePath
        specMap.put("xiaohongshu", (title, content, params) -> {
            String accountId = stringOrDefault(params, "accountId", "default");
            String contentFile = writeContentToTempFile(content);
            List<String> args = new ArrayList<>();
            args.add(accountId);
            args.add(title);
            args.add(contentFile);
            appendImages(args, params);
            return args;
        });

        // 抖音：accountId + title + contentFile + (video 模式或 image 模式)
        specMap.put("douyin", (title, content, params) -> {
            String accountId = stringOrDefault(params, "accountId", "default");
            String contentFile = writeContentToTempFile(content);
            String mode = stringOrDefault(params, "mode", "image");
            List<String> args = new ArrayList<>();
            args.add(accountId);
            args.add(title);
            args.add(contentFile);
            if ("video".equals(mode)) {
                String videoPath = stringOr(params, "videoPath");
                if (videoPath != null) {
                    args.add("--video");
                    args.add(videoPath);
                }
                String cover = stringOr(params, "coverPath");
                if (cover != null) {
                    args.add("--cover");
                    args.add(cover);
                }
                Object tags = params != null ? params.get("tags") : null;
                if (tags != null) {
                    args.add("--tags");
                    args.add(tags.toString());
                }
                args.add("--type");
                args.add("video");
            } else {
                appendImages(args, params);
            }
            return args;
        });
    }

    /**
     * 简单文本类平台的参数构造器：accountId + (title?) + contentFile。
     */
    private ScriptSpec simpleTextSpec(boolean includeTitle) {
        return (title, content, params) -> {
            String accountId = stringOrDefault(params, "accountId", "default");
            String contentFile = writeContentToTempFile(content);
            List<String> args = new ArrayList<>();
            args.add(accountId);
            if (includeTitle) args.add(title);
            args.add(contentFile);
            return args;
        };
    }

    /**
     * 把 imagePaths/images 列表追加到参数尾部。
     */
    @SuppressWarnings("unchecked")
    private void appendImages(List<String> args, Map<String, Object> params) {
        if (params == null) return;
        for (String key : new String[]{"imagePaths", "images"}) {
            Object v = params.get(key);
            if (v instanceof List) {
                for (Object p : (List<Object>) v) args.add(p.toString());
            }
        }
    }

    public PublishAdapter.PublishResult runPublish(String platform, String title,
                                                    String content, Map<String, Object> params) {
        totalInvocations.incrementAndGet();

        String scriptPath = scriptMap.get(platform);
        ScriptSpec spec = specMap.get(platform);
        if (scriptPath == null || spec == null) {
            return createErrorResult(platform, "不支持的平台: " + platform);
        }

        List<String> command = new ArrayList<>();
        command.add(pythonPath());
        command.add(scriptPath);

        try {
            List<String> platformArgs = spec.buildArgs(title, content, params);
            if (platformArgs == null) {
                return createErrorResult(platform, "ScriptSpec 返回 null");
            }
            command.addAll(platformArgs);
            if (redisBridge()) command.add("--redis");
        } catch (IOException ioe) {
            return createErrorResult(platform, "写入临时文件失败: " + ioe.getMessage());
        }

        log.info("执行Python发布脚本: platform={}, argv={}", platform, command);

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process process;
        try {
            process = pb.start();
        } catch (IOException e) {
            log.error("Python进程启动失败: platform={}", platform, e);
            return createErrorResult(platform, "启动 Python 失败: " + e.getMessage());
        }

        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        } catch (IOException e) {
            log.warn("读取Python输出异常: {}", e.getMessage());
        }

        int exitCode;
        try {
            exitCode = process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return createErrorResult(platform, "等待进程被中断");
        }

        String outputStr = output.toString().trim();

        if (exitCode == 0) {
            successCount.incrementAndGet();
            return parsePythonResult(platform, outputStr);
        } else {
            log.warn("Python脚本执行失败: platform={}, exitCode={}, output={}",
                    platform, exitCode, truncate(outputStr, 300));
            return createErrorResult(platform, "脚本退出码 " + exitCode + ": " + truncate(outputStr, 200));
        }
    }

    public boolean isPythonAvailable() {
        try {
            ProcessBuilder pb = new ProcessBuilder(pythonPath(), "--version");
            Process p = pb.start();
            int code = p.waitFor();
            return code == 0;
        } catch (Exception e) {
            return false;
        }
    }

    public Map<String, Object> getStats() {
        Map<String, Object> stats = new java.util.LinkedHashMap<>();
        stats.put("totalInvocations", totalInvocations.get());
        stats.put("successCount", successCount.get());
        stats.put("failureCount", totalInvocations.get() - successCount.get());
        stats.put("pythonAvailable", isPythonAvailable());
        stats.put("supportedPlatforms", scriptMap.keySet());
        return stats;
    }

    PublishAdapter.PublishResult parsePythonResult(String platform, String output) {
        PublishAdapter.PublishResult result = new PublishAdapter.PublishResult();
        result.setPlatform(platform);

        try {
            int jsonStart = output.indexOf('{');
            int jsonEnd = output.lastIndexOf('}');
            if (jsonStart < 0 || jsonEnd <= jsonStart) throw new IllegalArgumentException("未找到 JSON 输出");
            String json = output.substring(jsonStart, jsonEnd + 1);

            JsonNode root = objectMapper.readTree(json);
            int code = root.path("code").asInt(0);
            boolean success = root.path("data").path("success").asBoolean(code == 200);

            result.setSuccess(success);
            result.setMessage(root.path("message").asText(""));
            if (success) {
                JsonNode data = root.path("data");
                result.setArticleId(data.path("article_id").asText(platform + "_" + System.currentTimeMillis()));
                result.setArticleUrl(data.path("url").asText(""));
            }
        } catch (Exception e) {
            log.warn("解析 Python 输出失败: {}", e.getMessage());
            result.setSuccess(true);
            result.setMessage(truncate(output, 100));
            result.setArticleId(platform + "_" + System.currentTimeMillis());
        }
        return result;
    }

    private String writeContentToTempFile(String content) throws IOException {
        Path tempDir = Paths.get(System.getProperty("java.io.tmpdir"), "contentgen-publish");
        Files.createDirectories(tempDir);
        Path file = tempDir.resolve("content_" + System.currentTimeMillis() + ".md");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file.toString();
    }

    private String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) + "..." : s;
    }

    private PublishAdapter.PublishResult createErrorResult(String platform, String message) {
        PublishAdapter.PublishResult result = new PublishAdapter.PublishResult();
        result.setPlatform(platform);
        result.setSuccess(false);
        result.setMessage(message);
        return result;
    }

    private static String stringOr(Map<String, Object> params, String key) {
        if (params == null) return null;
        Object v = params.get(key);
        return v == null ? null : v.toString();
    }

    private static String stringOrDefault(Map<String, Object> params, String key, String def) {
        String v = stringOr(params, key);
        return v == null ? def : v;
    }

    private static String nullToEmpty(Map<String, Object> params, String key) {
        String v = stringOr(params, key);
        return v == null ? "" : v;
    }
}
