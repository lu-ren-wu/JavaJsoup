package com.contentgen.module.publish.adapter;

import com.contentgen.config.WeiboProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 微博发布适配器。
 */
@Component
public class WeiboAdapter extends PythonBackedAdapter {

    private static final String PLATFORM_NAME = "weibo";
    private static final int MAX_DAILY = 5;
    private static final int MIN_INTERVAL_SECONDS = 1800;

    @Autowired private WeiboProperties properties;

    @Override public String getPlatformName()           { return PLATFORM_NAME; }
    @Override public int    getMaxDailyPublish()        { return MAX_DAILY; }
    @Override public int    getMinIntervalSeconds()     { return MIN_INTERVAL_SECONDS; }
    @Override protected boolean isPlatformEnabled()     { return properties.isEnabled(); }
}
