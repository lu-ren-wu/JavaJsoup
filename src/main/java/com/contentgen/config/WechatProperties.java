package com.contentgen.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import java.util.ArrayList;
import java.util.List;

@Data
@Configuration
@ConfigurationProperties(prefix = "wechat")
public class WechatProperties {
    private boolean enabled = true;
    private String apiBase = "https://api.weixin.qq.com";
    private List<Account> accounts = new ArrayList<>();

    @Data
    public static class Account {
        private String accountId;
        private String appId;
        private String appSecret;
        private int maxDaily = 1;
        private boolean enabled = true;
    }
}
