package com.contentgen.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import java.util.ArrayList;
import java.util.List;

@Data
@Configuration
@ConfigurationProperties(prefix = "toutiao")
public class ToutiaoProperties {
    private boolean enabled = false;
    private List<Account> accounts = new ArrayList<>();

    @Data
    public static class Account {
        private String accountId;
        private String defaultType = "article";
        private int maxDaily = 10;
        private boolean enabled = true;
    }
}
