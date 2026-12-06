package com.shengdong.meetingaction.auth;

import java.util.List;

public record AuthDtos() {
    public record UserBrief(Long id, String username, String displayName, String role, String status) {
    }

    public record LoginResponse(String token, long expiresIn, UserBrief user) {
    }

    public record UpdateProfileRequest(String displayName) {
    }

    public record UserItem(Long id, String username, String displayName, String role, String status,
                           long meetingCount) {
    }

    public record UserListResponse(List<UserItem> items, long total, int page, int size) {
    }
}
