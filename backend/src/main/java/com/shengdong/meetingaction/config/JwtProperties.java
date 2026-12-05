package com.shengdong.meetingaction.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.jwt")
@Data
public class JwtProperties {
    private String secret = "change-me-in-local-only-32-bytes-min";
    private long ttlSeconds = 7200;
}
