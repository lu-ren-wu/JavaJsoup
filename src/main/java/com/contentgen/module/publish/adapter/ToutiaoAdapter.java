package com.contentgen.module.publish.adapter;

import com.contentgen.config.ToutiaoProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 头条号发布适配器（核心平台）。
 */
@Component
public class ToutiaoAdapter extends PythonBackedAdapter {

    private static final String PLATFORM_NAME = "toutiao";
    private static final int MAX_DAILY = 10;
    private static final int MIN_INTERVAL_SECONDS = 3600;

    @Autowired private ToutiaoProperties properties;

    @Override public String getPlatformName()           { return PLATFORM_NAME; }
    @Override public int    getMaxDailyPublish()        { return MAX_DAILY; }
    @Override public int    getMinIntervalSeconds()     { return MIN_INTERVAL_SECONDS; }
    @Override protected boolean isPlatformEnabled()     { return properties.isEnabled(); }
}
