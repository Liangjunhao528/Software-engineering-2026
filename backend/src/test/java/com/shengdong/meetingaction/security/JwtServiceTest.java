package com.shengdong.meetingaction.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.config.JwtProperties;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private JwtService service() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("test-secret-for-meetingaction-32-bytes-min");
        properties.setTtlSeconds(7200);
        return new JwtService(properties);
    }

    @Test
    void issuesAndParsesUserId() {
        JwtService jwt = service();
        String token = jwt.issue(7L, "USER");
        assertEquals(7L, jwt.parseUserId(token));
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwt = service();
        String token = jwt.issue(7L, "USER");
        ApiException error = assertThrows(ApiException.class, () -> jwt.parseUserId(token + "x"));
        assertEquals(ErrorCode.AUTH_002, error.getCode());
    }
}
