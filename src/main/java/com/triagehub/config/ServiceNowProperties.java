package com.triagehub.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@ConfigurationProperties(prefix = "servicenow")
public class ServiceNowProperties {
    private String baseUrl = "http://localhost:8089";
    private String username = "admin";
    private String password = "password";
    private SyncProperties sync = new SyncProperties();

    @Getter
    @Setter
    public static class SyncProperties {
        private String cron = "0 */5 * * * *";
        private int pageSize = 50;
        private boolean enabled = true;
    }
}
