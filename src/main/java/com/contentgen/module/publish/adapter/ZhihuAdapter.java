package com.contentgen.module.publish.adapter;

import com.contentgen.config.ZhihuProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 知乎发布适配器（核心平台）。
 */
@Component
public class ZhihuAdapter extends PythonBackedAdapter {

    private static final String PLATFORM_NAME = "zhihu";
    private static final int MAX_DAILY = 5;
    private static final int MIN_INTERVAL_SECONDS = 7200;

    @Autowired private ZhihuProperties properties;

    @Override public String getPlatformName()           { return PLATFORM_NAME; }
    @Override public int    getMaxDailyPublish()        { return MAX_DAILY; }
    @Override public int    getMinIntervalSeconds()     { return MIN_INTERVAL_SECONDS; }
    @Override protected boolean isPlatformEnabled()     { return properties.isEnabled(); }
}
