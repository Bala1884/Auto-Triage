package com.triagehub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.triagehub.config.JiraProperties;
import com.triagehub.config.ServiceNowProperties;

@SpringBootApplication
@EnableScheduling
@EnableAsync
@EnableConfigurationProperties({ServiceNowProperties.class, JiraProperties.class})
public class AutoTriageHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(AutoTriageHubApplication.class, args);
    }
}
