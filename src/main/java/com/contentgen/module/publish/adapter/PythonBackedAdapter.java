package com.contentgen.module.publish.adapter;

import com.contentgen.module.publish.service.PythonPublishRunner;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashMap;
import java.util.Map;

/**
 * Python 脚本驱动的发布适配器基类。
 *
 * <p>封装 Python-backed adapter 共同的"前置检查 → 调 Python 脚本 → 计数/标记"
 * 流程；子类只负责：
 * <ul>
 *   <li>声明平台名/限额（{@link #getPlatformName()} / {@link #getMaxDailyPublish()} / {@link #getMinIntervalSeconds()}）</li>
 *   <li>提供是否启用（{@link #isPlatformEnabled()}，由对应的 {@code *Properties} 提供）</li>
 *   <li>（可选）参数预处理（{@link #prepareParams(Map)}）</li>
 *   <li>（可选）发布前校验（{@link #preflight(Map)}，返回非 null 即视为失败）</li>
 *   <li>（可选）自定义 disabled 时的 mock 返回（{@link #mockResult()}）</li>
 * </ul>
 *
 * <p>频率控制和健康状态由父类 {@link AbstractPublishAdapter} 提供。
 */
@Slf4j
public abstract class PythonBackedAdapter extends AbstractPublishAdapter {

    @Autowired
    protected PythonPublishRunner pythonRunner;

    /** 是否在 yml 中启用了本平台（来自对应 {@code *Properties.isEnabled()}）。 */
    protected abstract boolean isPlatformEnabled();

    /**
     * 在调 Python 脚本前对 params 做预处理。
     * 默认实现：拷贝一份并确保 {@code accountId} 有默认值。
     * 子类需要的话可重写（例如追加 imagePaths/videoPath）。
     */
    protected Map<String, Object> prepareParams(Map<String, Object> params) {
        Map<String, Object> pp = new HashMap<>();
        if (params != null) pp.putAll(params);
        if (!pp.containsKey("accountId")) pp.put("accountId", "default");
        return pp;
    }

    /**
     * 发布前校验。返回 {@code null} 表示通过；
     * 返回非 null 的 {@link PublishResult} 会直接作为失败结果返回（不会调 Python）。
     *
     * <p>典型用途：抖音要求 videoPath 存在、小红书要求至少 1 张图。
     */
    protected PublishResult preflight(Map<String, Object> params) {
        return null;
    }

    /**
     * disabled 时返回的 mock 发布结果。默认实现基于平台名 + 时间戳。
     */
    protected PublishResult mockResult() {
        PublishResult r = new PublishResult();
        r.setPlatform(getPlatformName());
        r.setSuccess(true);
        r.setMessage("Mock 发布");
        r.setArticleId(getPlatformName() + "_mock_" + System.currentTimeMillis());
        return r;
    }

    @Override
    public final PublishResult publish(String title, String content, Map<String, Object> params) {
        PublishResult result = new PublishResult();
        result.setPlatform(getPlatformName());

        if (!isPlatformEnabled()) return mockResult();
        if (!isHealthy() || !canPublish()) {
            result.setSuccess(false);
            result.setMessage("平台异常或已达上限");
            return result;
        }

        PublishResult pre = preflight(params);
        if (pre != null) return pre;

        try {
            Map<String, Object> pp = prepareParams(params);
            PublishResult pr = pythonRunner.runPublish(getPlatformName(), title, content, pp);
            if (pr.isSuccess()) {
                recordPublish();
                onPublishSuccess(pp, pr);
            } else {
                markUnhealthy(pr.getMessage());
            }
            return pr;
        } catch (Exception e) {
            markUnhealthy(e.getMessage());
            log.error("平台 {} 发布异常", getPlatformName(), e);
            result.setSuccess(false);
            result.setMessage(e.getMessage());
            return result;
        }
    }

    /**
     * 发布成功后的副作用钩子（默认空操作）。
     * 子类可以在这里写 Content / PublishRecord 持久化。
     */
    protected void onPublishSuccess(Map<String, Object> params, PublishResult result) {
        // no-op by default
    }

    @Override
    public boolean validate() {
        return isPlatformEnabled() && pythonRunner.isPythonAvailable();
    }
}
