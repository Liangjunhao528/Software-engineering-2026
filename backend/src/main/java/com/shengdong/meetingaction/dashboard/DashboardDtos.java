package com.shengdong.meetingaction.dashboard;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class DashboardDtos {
    private DashboardDtos() {
    }

    public record RecentMeeting(Long id, String title, LocalDate meetingDate, String status,
                                long actionCount, long pendingCount) {
    }

    public record TodoItem(Long id, String task, Long meetingId, LocalDate deadline, String status) {
    }

    public record AgentHealth(double successRate, long totalRuns, LocalDateTime lastRunAt, String lastStatus) {
    }

    public record DashboardSummary(long meetingCount, long pendingActionCount, double completionRate,
                                   List<RecentMeeting> recentMeetings, List<TodoItem> todayTodos,
                                   AgentHealth agentHealth) {
    }
}
