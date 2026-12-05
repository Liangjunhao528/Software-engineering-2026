package com.shengdong.meetingaction.admin;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.entity.AgentRun;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.entity.SysUser;
import com.shengdong.meetingaction.mapper.AgentRunMapper;
import com.shengdong.meetingaction.mapper.MeetingMapper;
import com.shengdong.meetingaction.mapper.SysUserMapper;
import com.shengdong.meetingaction.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {
    private final SysUserMapper userMapper;
    private final MeetingMapper meetingMapper;
    private final AgentRunMapper runMapper;

    public AdminService(SysUserMapper userMapper, MeetingMapper meetingMapper, AgentRunMapper runMapper) {
        this.userMapper = userMapper;
        this.meetingMapper = meetingMapper;
        this.runMapper = runMapper;
    }

    @Transactional(readOnly = true)
    public AdminDtos.AdminStats stats(CurrentUser user) {
        requireAdmin(user);
        List<Meeting> meetings = meetingMapper.selectList(null);
        List<AgentRun> runs = runMapper.selectList(new LambdaQueryWrapper<AgentRun>()
                .orderByDesc(AgentRun::getStartedAt));

        long success = runs.stream().filter(r -> "SUCCESS".equals(r.getStatus())).count();
        long failed = runs.stream().filter(r -> "FAILED".equals(r.getStatus())).count();
        double successRate = success + failed == 0 ? 0.0 : round(success / (double) (success + failed));

        LocalDate today = LocalDate.now();
        Map<LocalDate, long[]> byDate = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            byDate.put(today.minusDays(i), new long[2]);
        }
        for (Meeting meeting : meetings) {
            if (meeting.getCreatedAt() != null) {
                long[] counts = byDate.get(meeting.getCreatedAt().toLocalDate());
                if (counts != null) {
                    counts[0]++;
                }
            }
        }
        for (AgentRun run : runs) {
            if (run.getStartedAt() != null) {
                long[] counts = byDate.get(run.getStartedAt().toLocalDate());
                if (counts != null) {
                    counts[1]++;
                }
            }
        }
        List<AdminDtos.TrendPoint> trend = byDate.entrySet().stream()
                .map(e -> new AdminDtos.TrendPoint(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .toList();

        Map<String, Long> share = new LinkedHashMap<>();
        for (AgentRun run : runs) {
            String model = run.getModel() == null ? "unknown" : run.getModel();
            share.merge(model, 1L, Long::sum);
        }
        List<AdminDtos.ModelShare> modelShare = share.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(e -> new AdminDtos.ModelShare(e.getKey(), e.getValue()))
                .toList();

        List<AdminDtos.AgentRunSummary> recentRuns = runs.stream().limit(10)
                .map(r -> new AdminDtos.AgentRunSummary(r.getId(), r.getMeetingId(), r.getStage(), r.getModel(),
                        r.getStatus(), r.getLatencyMs() == null ? 0 : r.getLatencyMs(), r.getStartedAt()))
                .toList();
        return new AdminDtos.AdminStats(userMapper.selectCount(null), meetings.size(), runs.size(),
                successRate, trend, modelShare, recentRuns);
    }

    @Transactional(readOnly = true)
    public AdminDtos.AdminUserListResponse users(CurrentUser user, String keyword, String role, String status,
                                                 int page, int size) {
        requireAdmin(user);
        if (page < 1 || size < 1 || size > 100) {
            throw new ApiException(ErrorCode.COMMON_400, "page 从 1 开始，size 为 1-100");
        }
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            if (value.length() > 40) {
                throw new ApiException(ErrorCode.COMMON_400, "keyword 最长 40 字符");
            }
            wrapper.and(w -> w.like(SysUser::getUsername, value).or().like(SysUser::getDisplayName, value));
        }
        if (role != null && !role.isBlank()) {
            wrapper.eq(SysUser::getRole, role);
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(SysUser::getStatus, status);
        }
        wrapper.orderByAsc(SysUser::getId);
        Page<SysUser> result = userMapper.selectPage(new Page<>(page, size), wrapper);
        List<AdminDtos.AdminUser> items = new ArrayList<>();
        for (SysUser account : result.getRecords()) {
            long meetingCount = meetingMapper.selectCount(new LambdaQueryWrapper<Meeting>()
                    .eq(Meeting::getCreatedBy, account.getId()));
            items.add(new AdminDtos.AdminUser(account.getId(), account.getUsername(),
                    account.getDisplayName(), account.getRole(), account.getStatus(), meetingCount,
                    account.getCreatedAt()));
        }
        return new AdminDtos.AdminUserListResponse(items, result.getTotal(), page, size);
    }

    private void requireAdmin(CurrentUser user) {
        if (!user.isAdmin()) {
            throw new ApiException(ErrorCode.AUTH_004);
        }
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
