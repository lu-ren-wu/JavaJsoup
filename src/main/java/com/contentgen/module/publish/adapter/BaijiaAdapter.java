package com.contentgen.module.publish.adapter;

import com.contentgen.config.BaijiaProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 百家号发布适配器。
 */
@Component
public class BaijiaAdapter extends PythonBackedAdapter {

    private static final String PLATFORM_NAME = "baijia";
    private static final int MAX_DAILY = 10;
    private static final int MIN_INTERVAL_SECONDS = 3600;

    @Autowired private BaijiaProperties properties;

    @Override public String getPlatformName()           { return PLATFORM_NAME; }
    @Override public int    getMaxDailyPublish()        { return MAX_DAILY; }
    @Override public int    getMinIntervalSeconds()     { return MIN_INTERVAL_SECONDS; }
    @Override protected boolean isPlatformEnabled()     { return properties.isEnabled(); }
}
