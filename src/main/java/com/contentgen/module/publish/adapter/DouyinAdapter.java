package com.contentgen.module.publish.adapter;

import com.contentgen.config.DouyinProperties;
import com.contentgen.module.publish.service.PublishRecordService;
import com.contentgen.repository.ContentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 抖音发布适配器。
 *
 * <p>支持两种模式：
 * <ul>
 *   <li>图文模式 ({@code mode=image})：必须传至少 1 张图片</li>
 *   <li>视频模式 ({@code mode=video})：必须传 {@code videoPath}</li>
 * </ul>
 * 显式传 {@code mode=auto} 时，会根据 {@code videoPath} 是否存在自动判断。
 */
@Component
public class DouyinAdapter extends PythonBackedAdapter {

    private static final String PLATFORM_NAME = "douyin";
    private static final int MAX_DAILY = 3;
    private static final int MIN_INTERVAL_SECONDS = 7200;

    @Autowired private DouyinProperties properties;
    @Autowired(required = false) private ContentRepository contentRepository;
    @Autowired(required = false) private PublishRecordService recordService;

    @Override public String getPlatformName()       { return PLATFORM_NAME; }
    @Override public int    getMaxDailyPublish()    { return MAX_DAILY; }
    @Override public int    getMinIntervalSeconds() { return MIN_INTERVAL_SECONDS; }
    @Override protected boolean isPlatformEnabled() { return properties.isEnabled(); }

    @Override
    protected PublishResult preflight(Map<String, Object> params) {
        String mode = resolveMode(params);
        if ("video".equals(mode)) {
            String videoPath = stringOr(params, "videoPath");
            if (videoPath == null || !new File(videoPath).exists()) {
                return fail("视频模式必须传 videoPath");
            }
        } else {
            if (resolveImages(params).isEmpty()) {
                return fail("图文模式必须传至少 1 张图片");
            }
        }
        return null;
    }

    @Override
    protected Map<String, Object> prepareParams(Map<String, Object> params) {
        Map<String, Object> pp = super.prepareParams(params);
        String mode = resolveMode(params);
        pp.put("mode", mode);
        if ("video".equals(mode)) {
            pp.put("videoPath", stringOr(params, "videoPath"));
            String cover = stringOr(params, "coverPath");
            if (cover != null) pp.put("coverPath", cover);
            if (params != null && params.get("tags") != null) pp.put("tags", params.get("tags"));
        } else {
            pp.put("imagePaths", resolveImages(params));
        }
        return pp;
    }

    @Override
    protected void onPublishSuccess(Map<String, Object> params, PublishResult pr) {
        if (params == null) return;
        Long contentId = longOr(params.get("contentId"));
        String accountId = stringOr(params, "accountId");
        if (contentId == null || recordService == null) return;

        if ("video".equals(resolveMode(params))) {
            Integer duration = params.get("videoDuration") instanceof Number
                    ? ((Number) params.get("videoDuration")).intValue() : null;
            recordService.saveVideoSuccess(contentId, PLATFORM_NAME,
                    pr.getArticleId(), pr.getArticleUrl(), accountId,
                    stringOr(params, "videoPath"), duration, null, null, null);
        } else {
            recordService.saveSuccess(contentId, PLATFORM_NAME,
                    pr.getArticleId(), pr.getArticleUrl(), accountId);
        }
        updateContent(contentId, pr);
    }

    private String resolveMode(Map<String, Object> params) {
        if (params == null) return "image";
        Object m = params.get("mode");
        if (m == null) return "image";
        String mode = m.toString();
        if ("auto".equals(mode)) {
            Object videoPath = params.get("videoPath");
            return videoPath != null ? "video" : "image";
        }
        return mode;
    }

    @SuppressWarnings("unchecked")
    private List<String> resolveImages(Map<String, Object> params) {
        List<String> paths = new ArrayList<>();
        if (params != null) {
            for (String key : new String[]{"imagePaths", "images"}) {
                Object v = params.get(key);
                if (v instanceof List) {
                    for (Object o : (List<Object>) v) {
                        File f = new File(o.toString());
                        if (f.exists()) paths.add(f.getAbsolutePath());
                    }
                }
            }
        }
        return paths;
    }

    private void updateContent(Long contentId, PublishResult pr) {
        if (contentRepository == null) return;
        contentRepository.findById(contentId).ifPresent(c -> {
            c.setArticleId(pr.getArticleId());
            c.setArticleUrl(pr.getArticleUrl());
            c.setStatus("PUBLISHED");
            contentRepository.save(c);
        });
    }

    private PublishResult fail(String message) {
        PublishResult r = new PublishResult();
        r.setPlatform(PLATFORM_NAME);
        r.setSuccess(false);
        r.setMessage(message);
        return r;
    }

    private static String stringOr(Map<String, Object> params, String key) {
        if (params == null) return null;
        Object v = params.get(key);
        return v == null ? null : v.toString();
    }

    private static Long longOr(Object v) {
        if (v == null) return null;
        try { return Long.valueOf(v.toString()); } catch (NumberFormatException e) { return null; }
    }
}
