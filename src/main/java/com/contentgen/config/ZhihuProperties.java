package com.contentgen.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import java.util.ArrayList;
import java.util.List;

@Data
@Configuration
@ConfigurationProperties(prefix = "zhihu")
public class ZhihuProperties {
    private boolean enabled = false;
    private boolean useSelenium = true;
    private List<Account> accounts = new ArrayList<>();

    @Data
    public static class Account {
        private String accountId;
        private int maxDaily = 5;
        private boolean enabled = true;
    }
}
