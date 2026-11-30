package com.triagehub.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@ConfigurationProperties(prefix = "jira")
public class JiraProperties {
    private String baseUrl = "http://localhost:8090";
    private String username = "jira_bot";
    private String apiToken = "mock_token";
    private String projectKey = "ITSM";
    private int recurringThreshold = 3;
    private int windowMinutes = 60;
}
