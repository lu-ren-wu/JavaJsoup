package com.contentgen.module.publish.adapter;

import com.contentgen.config.XiaohongshuProperties;
import com.contentgen.module.publish.service.PublishRecordService;
import com.contentgen.repository.ContentRepository;
import com.contentgen.service.DynamicConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 小红书发布适配器。
 *
 * <p>小红书发布必须配图。当调用方没有传 {@code imagePaths} 时，
 * 会从 yml / DynamicConfig 中的 {@code xiaohongshu.image.local-dir} 目录里抓取第一张 jpg/png。
 */
@Component
public class XiaohongshuAdapter extends PythonBackedAdapter {

    private static final String PLATFORM_NAME = "xiaohongshu";
    private static final int MAX_DAILY = 3;
    private static final int MIN_INTERVAL_SECONDS = 7200;

    @Autowired private XiaohongshuProperties properties;
    @Autowired(required = false) private ContentRepository contentRepository;
    @Autowired(required = false) private PublishRecordService recordService;
    @Autowired private DynamicConfigService dynamicConfigService;

    @Override public String getPlatformName()       { return PLATFORM_NAME; }
    @Override public int    getMaxDailyPublish()    { return MAX_DAILY; }
    @Override public int    getMinIntervalSeconds() { return MIN_INTERVAL_SECONDS; }
    @Override protected boolean isPlatformEnabled() { return properties.isEnabled(); }

    @Override
    protected PublishResult preflight(Map<String, Object> params) {
        if (resolveImages(params).isEmpty()) {
            return fail("小红书必须传至少 1 张图片");
        }
        return null;
    }

    @Override
    protected Map<String, Object> prepareParams(Map<String, Object> params) {
        Map<String, Object> pp = super.prepareParams(params);
        pp.put("imagePaths", resolveImages(params));
        return pp;
    }

    @Override
    protected void onPublishSuccess(Map<String, Object> params, PublishResult pr) {
        if (params == null) return;
        Long contentId = longOr(params.get("contentId"));
        String accountId = stringOr(params, "accountId");
        if (contentId == null || recordService == null) return;

        recordService.saveSuccess(contentId, PLATFORM_NAME,
                pr.getArticleId(), pr.getArticleUrl(), accountId);

        if (contentRepository != null) {
            contentRepository.findById(contentId).ifPresent(c -> {
                c.setArticleId(pr.getArticleId());
                c.setArticleUrl(pr.getArticleUrl());
                c.setStatus("PUBLISHED");
                contentRepository.save(c);
            });
        }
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
        if (paths.isEmpty()) {
            String dir = dynamicConfigService.getString("xiaohongshu.image.local-dir", "/data/xhs-images");
            File d = new File(dir);
            if (d.exists() && d.isDirectory()) {
                File[] matches = d.listFiles((file, name) -> {
                    String n = name.toLowerCase();
                    return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png");
                });
                if (matches != null && matches.length > 0) {
                    paths.add(matches[0].getAbsolutePath());
                }
            }
        }
        return paths;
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
