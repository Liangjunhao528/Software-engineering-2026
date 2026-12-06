package com.shengdong.meetingaction.admin;

import com.shengdong.meetingaction.security.AuthContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/stats")
    public AdminDtos.AdminStats stats() {
        return adminService.stats(AuthContext.require());
    }

    @GetMapping("/users")
    public AdminDtos.AdminUserListResponse users(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminService.users(AuthContext.require(), keyword, role, status, page, size);
    }
}
