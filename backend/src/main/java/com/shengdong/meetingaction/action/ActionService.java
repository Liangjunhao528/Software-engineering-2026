package com.shengdong.meetingaction.action;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.entity.MeetingMember;
import com.shengdong.meetingaction.entity.Notification;
import com.shengdong.meetingaction.mapper.ActionItemMapper;
import com.shengdong.meetingaction.mapper.MeetingMemberMapper;
import com.shengdong.meetingaction.mapper.NotificationMapper;
import com.shengdong.meetingaction.meeting.MeetingService;
import com.shengdong.meetingaction.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ActionService {
    private final ActionItemMapper actionMapper;
    private final MeetingMemberMapper memberMapper;
    private final NotificationMapper notificationMapper;
    private final MeetingService meetingService;
    private final TransactionTemplate transactionTemplate;

    public ActionService(ActionItemMapper actionMapper, MeetingMemberMapper memberMapper,
                         NotificationMapper notificationMapper, MeetingService meetingService,
                         TransactionTemplate transactionTemplate) {
        this.actionMapper = actionMapper;
        this.memberMapper = memberMapper;
        this.notificationMapper = notificationMapper;
        this.meetingService = meetingService;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional(readOnly = true)
    public ActionDtos.ActionListResponse list(Long meetingId, CurrentUser user) {
        meetingService.requireOwned(meetingId, user);
        List<ActionItem> actions = actionMapper.selectList(new LambdaQueryWrapper<ActionItem>()
                .eq(ActionItem::getMeetingId, meetingId)
                .orderByAsc(ActionItem::getDeadline)
                .orderByAsc(ActionItem::getId));
        List<ActionDtos.ActionView> items = actions.stream().map(this::view).toList();
        return new ActionDtos.ActionListResponse(meetingId, items, stats(actions));
    }

    @Transactional
    public ActionDtos.ActionView patch(Long id, ActionDtos.ActionPatchRequest request, CurrentUser user) {
        ActionItem action = requireAction(id);
        meetingService.requireOwned(action.getMeetingId(), user);
        String command = request.getAction();
        if (command == null) {
            throw new ApiException(ErrorCode.COMMON_400, "action 不能为空");
        }
        switch (command) {
            case "UPDATE" -> update(action, request);
            case "CONFIRM" -> confirm(action);
            case "CANCEL" -> transition(action, "CANCELLED", List.of("PENDING", "CONFIRMED"));
            case "START" -> transition(action, "IN_PROGRESS", List.of("CONFIRMED"));
            case "DONE" -> transition(action, "DONE", List.of("IN_PROGRESS"));
            default -> throw new ApiException(ErrorCode.COMMON_400, "不支持的动作命令: " + command);
        }
        return view(requireAction(id));
    }

    public ActionDtos.BatchConfirmResponse batchConfirm(ActionDtos.BatchConfirmRequest request, CurrentUser user) {
        if (request.ids() == null || request.ids().isEmpty() || request.ids().size() > 100) {
            throw new ApiException(ErrorCode.COMMON_400, "ids 数量必须为 1-100");
        }
        List<ActionDtos.BatchResult> results = new ArrayList<>();
        int success = 0;
        for (Long id : request.ids()) {
            try {
                transactionTemplate.executeWithoutResult(status -> confirmInternal(id, user));
                results.add(new ActionDtos.BatchResult(id, true, null, null));
                success++;
            } catch (ApiException ex) {
                results.add(new ActionDtos.BatchResult(id, false, ex.getCode().name(), ex.getMessage()));
            } catch (RuntimeException ex) {
                results.add(new ActionDtos.BatchResult(id, false, ErrorCode.COMMON_500.name(), "确认失败"));
            }
        }
        return new ActionDtos.BatchConfirmResponse(results, success, results.size() - success);
    }

    private void confirmInternal(Long id, CurrentUser user) {
        ActionItem action = requireAction(id);
        meetingService.requireOwned(action.getMeetingId(), user);
        confirm(action);
    }

    private void confirm(ActionItem action) {
        if (!"PENDING".equals(action.getStatus())) {
            throw new ApiException(ErrorCode.ACTION_003);
        }
        if (isBlank(action.getOwnerName()) || action.getDeadline() == null) {
            throw new ApiException(ErrorCode.ACTION_001);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = actionMapper.confirmIfPending(action.getId(), now);
        if (rows == 0) {
            throw new ApiException(ErrorCode.ACTION_003);
        }
        Meeting meeting = meetingService.requireOwned(action.getMeetingId(), currentUser());
        Long recipient = action.getOwnerUserId() != null ? action.getOwnerUserId() : meeting.getCreatedBy();
        Notification notification = new Notification();
        notification.setUserId(recipient);
        notification.setTitle("行动项已确认");
        notification.setContent("「" + action.getTask() + "」已确认，负责人：" + action.getOwnerName());
        notification.setReadFlag(false);
        notification.setCreatedAt(now);
        notificationMapper.insert(notification);
    }

    private CurrentUser currentUser() {
        return com.shengdong.meetingaction.security.AuthContext.require();
    }

    private void update(ActionItem action, ActionDtos.ActionPatchRequest request) {
        if (!List.of("PENDING", "CONFIRMED").contains(action.getStatus())) {
            throw new ApiException(ErrorCode.ACTION_004);
        }
        if (request.getTask() != null) {
            String task = request.getTask().trim();
            if (task.isEmpty()) {
                throw new ApiException(ErrorCode.COMMON_400, "task 不能为空");
            }
            action.setTask(task);
        }
        if (request.isOwnerMemberIdPresent() && request.getOwnerMemberId() != null) {
            applyOwnerMember(action, request.getOwnerMemberId());
        } else if (request.isOwnerNamePresent()) {
            applyOwnerName(action, request.getOwnerName());
        } else if (request.isOwnerMemberIdPresent()) {
            clearOwner(action);
        }
        if (request.isDeadlinePresent()) {
            LocalDate deadline = request.getDeadline();
            action.setDeadline(deadline);
        }
        action.setUpdatedAt(LocalDateTime.now());
        actionMapper.updateById(action);
    }

    private void applyOwnerMember(ActionItem action, Long ownerId) {
        MeetingMember member = memberMapper.selectById(ownerId);
        if (member == null || !action.getMeetingId().equals(member.getMeetingId())) {
            throw new ApiException(ErrorCode.ACTION_005, "负责人不属于该会议");
        }
        action.setOwnerMemberId(member.getId());
        action.setOwnerName(member.getName());
        action.setOwnerUserId(member.getUserId());
    }

    private void applyOwnerName(ActionItem action, String rawName) {
        String name = rawName == null ? null : rawName.trim();
        if (name == null || name.isEmpty()) {
            clearOwner(action);
            return;
        }
        if (name.length() > 40) {
            throw new ApiException(ErrorCode.COMMON_400, "负责人姓名不能超过 40 字");
        }
        MeetingMember member = memberMapper.selectOne(new LambdaQueryWrapper<MeetingMember>()
                .eq(MeetingMember::getMeetingId, action.getMeetingId())
                .and(w -> w.eq(MeetingMember::getName, name).or().eq(MeetingMember::getAlias, name))
                .last("LIMIT 1"));
        if (member != null) {
            action.setOwnerMemberId(member.getId());
            action.setOwnerName(member.getName());
            action.setOwnerUserId(member.getUserId());
        } else {
            action.setOwnerMemberId(null);
            action.setOwnerName(name);
            action.setOwnerUserId(null);
        }
    }

    private void clearOwner(ActionItem action) {
        action.setOwnerMemberId(null);
        action.setOwnerName(null);
        action.setOwnerUserId(null);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void transition(ActionItem action, String target, List<String> allowedFrom) {
        if (!allowedFrom.contains(action.getStatus())) {
            throw new ApiException(ErrorCode.ACTION_004,
                    "状态 " + action.getStatus() + " 不能变更为 " + target);
        }
        action.setStatus(target);
        action.setUpdatedAt(LocalDateTime.now());
        actionMapper.updateById(action);
    }

    private ActionItem requireAction(Long id) {
        ActionItem action = actionMapper.selectById(id);
        if (action == null) {
            throw new ApiException(ErrorCode.ACTION_005);
        }
        return action;
    }

    private ActionDtos.ActionView view(ActionItem action) {
        List<String> reasons = new ArrayList<>();
        if ("PENDING".equals(action.getStatus())) {
            if (isBlank(action.getOwnerName())) {
                reasons.add("负责人未设置");
            }
            if (action.getDeadline() == null) {
                reasons.add("截止时间未设置");
            }
        }
        boolean confirmable = "PENDING".equals(action.getStatus()) && reasons.isEmpty();
        return new ActionDtos.ActionView(action.getId(), action.getMeetingId(), action.getTask(),
                action.getOwnerMemberId(), action.getOwnerName(), action.getOwnerUserId(),
                action.getDeadline(), action.getStatus(), action.getSourceRef(), confirmable, reasons,
                action.getCreatedAt(), action.getUpdatedAt(), action.getConfirmedAt());
    }

    private ActionDtos.ActionStats stats(List<ActionItem> actions) {
        long pending = actions.stream().filter(a -> "PENDING".equals(a.getStatus())).count();
        long confirmed = actions.stream().filter(a -> "CONFIRMED".equals(a.getStatus())).count();
        long inProgress = actions.stream().filter(a -> "IN_PROGRESS".equals(a.getStatus())).count();
        long done = actions.stream().filter(a -> "DONE".equals(a.getStatus())).count();
        long cancelled = actions.stream().filter(a -> "CANCELLED".equals(a.getStatus())).count();
        long denominator = confirmed + inProgress + done;
        BigDecimal rate = denominator == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(done).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
        return new ActionDtos.ActionStats(actions.size(), pending, confirmed, inProgress, done, cancelled, rate);
    }
}
