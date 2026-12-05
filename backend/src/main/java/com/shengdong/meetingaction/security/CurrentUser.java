package com.shengdong.meetingaction.security;

public record CurrentUser(Long id, String username, String displayName, String role) {
    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
