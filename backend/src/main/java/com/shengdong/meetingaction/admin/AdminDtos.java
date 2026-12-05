package com.shengdong.meetingaction.admin;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class AdminDtos {
    private AdminDtos() {
    }

    public record TrendPoint(LocalDate date, long meetings, long runs) {
    }

    public record ModelShare(String model, long runs) {
    }

    public record AgentRunSummary(Long id, Long meetingId, String stage, String model, String status,
                                  long latencyMs, LocalDateTime createdAt) {
    }

    public record AdminStats(long userCount, long meetingCount, long agentRunCount, double successRate,
                             List<TrendPoint> trend7d, List<ModelShare> modelShare,
                             List<AgentRunSummary> recentRuns) {
    }

    public record AdminUser(Long id, String username, String displayName, String role, String status,
                            long meetingCount, LocalDateTime createdAt) {
    }

    public record AdminUserListResponse(List<AdminUser> items, long total, long page, long size) {
    }
}
