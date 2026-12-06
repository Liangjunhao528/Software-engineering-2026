package com.shengdong.meetingaction.dashboard;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.AgentRun;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.mapper.ActionItemMapper;
import com.shengdong.meetingaction.mapper.AgentRunMapper;
import com.shengdong.meetingaction.mapper.MeetingMapper;
import com.shengdong.meetingaction.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final MeetingMapper meetingMapper;
    private final ActionItemMapper actionMapper;
    private final AgentRunMapper runMapper;

    public DashboardService(MeetingMapper meetingMapper, ActionItemMapper actionMapper,
                            AgentRunMapper runMapper) {
        this.meetingMapper = meetingMapper;
        this.actionMapper = actionMapper;
        this.runMapper = runMapper;
    }

    @Transactional(readOnly = true)
    public DashboardDtos.DashboardSummary summary(CurrentUser user) {
        List<Meeting> meetings = meetingMapper.selectList(new LambdaQueryWrapper<Meeting>()
                .eq(Meeting::getCreatedBy, user.id())
                .orderByDesc(Meeting::getMeetingTime)
                .orderByDesc(Meeting::getId));
        List<Long> meetingIds = meetings.stream().map(Meeting::getId).toList();
        List<ActionItem> actions = meetingIds.isEmpty() ? List.of()
                : actionMapper.selectList(new LambdaQueryWrapper<ActionItem>()
                        .in(ActionItem::getMeetingId, meetingIds));
        List<AgentRun> runs = meetingIds.isEmpty() ? List.of()
                : runMapper.selectList(new LambdaQueryWrapper<AgentRun>()
                        .in(AgentRun::getMeetingId, meetingIds)
                        .orderByDesc(AgentRun::getStartedAt));

        long pending = actions.stream().filter(a -> "PENDING".equals(a.getStatus())).count();
        long confirmed = actions.stream().filter(a -> "CONFIRMED".equals(a.getStatus())).count();
        long inProgress = actions.stream().filter(a -> "IN_PROGRESS".equals(a.getStatus())).count();
        long done = actions.stream().filter(a -> "DONE".equals(a.getStatus())).count();
        long denominator = confirmed + inProgress + done;
        double rate = denominator == 0 ? 0.0 : round(done / (double) denominator);

        List<DashboardDtos.RecentMeeting> recent = meetings.stream().limit(5).map(m -> {
            long actionCount = actions.stream().filter(a -> m.getId().equals(a.getMeetingId())).count();
            long pendingCount = actions.stream()
                    .filter(a -> m.getId().equals(a.getMeetingId()) && "PENDING".equals(a.getStatus())).count();
            return new DashboardDtos.RecentMeeting(m.getId(), m.getTitle(), m.getMeetingTime(),
                    m.getStatus(), actionCount, pendingCount);
        }).toList();

        LocalDate today = LocalDate.now();
        List<DashboardDtos.TodoItem> todos = actions.stream()
                .filter(a -> a.getDeadline() != null && !a.getDeadline().isAfter(today))
                .filter(a -> List.of("PENDING", "CONFIRMED", "IN_PROGRESS").contains(a.getStatus()))
                .sorted(Comparator.comparing(ActionItem::getDeadline).thenComparing(ActionItem::getId))
                .limit(5)
                .map(a -> new DashboardDtos.TodoItem(a.getId(), a.getTask(), a.getMeetingId(),
                        a.getDeadline(), a.getStatus()))
                .toList();

        long success = runs.stream().filter(r -> "SUCCESS".equals(r.getStatus())).count();
        long failed = runs.stream().filter(r -> "FAILED".equals(r.getStatus())).count();
        double successRate = success + failed == 0 ? 0.0 : round(success / (double) (success + failed));
        AgentRun last = runs.isEmpty() ? null : runs.get(0);
        DashboardDtos.AgentHealth health = new DashboardDtos.AgentHealth(successRate, runs.size(),
                last == null ? null : last.getStartedAt(), last == null ? null : last.getStatus());

        return new DashboardDtos.DashboardSummary(meetings.size(), pending, rate, recent, new ArrayList<>(todos),
                health);
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
