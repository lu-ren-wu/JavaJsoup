package com.contentgen.module.publish.adapter;

import com.contentgen.config.BilibiliProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * B 站发布适配器。
 */
@Component
public class BilibiliAdapter extends PythonBackedAdapter {

    private static final String PLATFORM_NAME = "bilibili";
    private static final int MAX_DAILY = 2;
    private static final int MIN_INTERVAL_SECONDS = 7200;

    @Autowired private BilibiliProperties properties;

    @Override public String getPlatformName()           { return PLATFORM_NAME; }
    @Override public int    getMaxDailyPublish()        { return MAX_DAILY; }
    @Override public int    getMinIntervalSeconds()     { return MIN_INTERVAL_SECONDS; }
    @Override protected boolean isPlatformEnabled()     { return properties.isEnabled(); }
}
