package com.shengdong.meetingaction.auth;

import com.shengdong.meetingaction.security.AuthContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/me")
public class MeController {
    private final AuthService authService;

    public MeController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public AuthDtos.UserBrief me() {
        return authService.me(AuthContext.require().id());
    }
}
