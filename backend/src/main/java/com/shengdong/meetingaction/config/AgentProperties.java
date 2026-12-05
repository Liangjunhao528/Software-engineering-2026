package com.shengdong.meetingaction.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.agent")
@Data
public class AgentProperties {
    private String mode = "mock";
    private String baseUrl = "";
    private int timeoutSeconds = 60;
}
