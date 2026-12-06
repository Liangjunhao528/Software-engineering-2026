package com.shengdong.meetingaction.question;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shengdong.meetingaction.clarification.ClarificationService;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.ClarifyQuestion;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.entity.MeetingMember;
import com.shengdong.meetingaction.mapper.ActionItemMapper;
import com.shengdong.meetingaction.mapper.ClarifyQuestionMapper;
import com.shengdong.meetingaction.mapper.MeetingMemberMapper;
import com.shengdong.meetingaction.meeting.MeetingService;
import com.shengdong.meetingaction.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuestionService {
    private static final Set<String> NO_ACTION_ANSWERS =
            Set.of("无", "没有", "不需要", "none", "no", "no_action");

    private final ClarifyQuestionMapper questionMapper;
    private final ActionItemMapper actionMapper;
    private final MeetingMemberMapper memberMapper;
    private final MeetingService meetingService;
    private final ClarificationService clarificationService;
    private final ObjectMapper objectMapper;

    public QuestionService(ClarifyQuestionMapper questionMapper, ActionItemMapper actionMapper,
                           MeetingMemberMapper memberMapper, MeetingService meetingService,
                           ClarificationService clarificationService, ObjectMapper objectMapper) {
        this.questionMapper = questionMapper;
        this.actionMapper = actionMapper;
        this.memberMapper = memberMapper;
        this.meetingService = meetingService;
        this.clarificationService = clarificationService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public QuestionDtos.QuestionListResponse list(Long meetingId, CurrentUser user) {
        meetingService.requireOwned(meetingId, user);
        List<ClarifyQuestion> questions = questionMapper.selectList(new LambdaQueryWrapper<ClarifyQuestion>()
                .eq(ClarifyQuestion::getMeetingId, meetingId)
                .orderByAsc(ClarifyQuestion::getCreatedAt)
                .orderByAsc(ClarifyQuestion::getId));
        return new QuestionDtos.QuestionListResponse(meetingId,
                questions.stream().map(this::view).toList());
    }

    @Transactional
    public QuestionDtos.AnswerResponse answer(Long id, QuestionDtos.AnswerRequest request, CurrentUser user) {
        ClarifyQuestion question = requireQuestion(id);
        Meeting meeting = meetingService.requireOwned(question.getMeetingId(), user);
        if (!"OPEN".equals(question.getStatus())) {
            throw new ApiException(ErrorCode.QUESTION_001);
        }
        String providedAnswer = trimToNull(request.getAnswer());
        String optionValue = trimToNull(request.getOptionValue());
        if (providedAnswer == null && optionValue == null) {
            throw new ApiException(ErrorCode.COMMON_400, "answer 与 optionValue 至少传一个");
        }

        LocalDateTime now = LocalDateTime.now();
        ActionItem action = null;
        Long appliedActionId = null;
        if ("MISSING_ACTION".equals(question.getField())) {
            appliedActionId = applyMissingAction(meeting, optionValue != null ? optionValue : providedAnswer, now);
            question.setAppliedTo(appliedActionId == null ? "NO_ACTION" : String.valueOf(appliedActionId));
        } else {
            action = requireActionForQuestion(question, user);
            switch (question.getField()) {
                case "OWNER_MEMBER_ID" -> applyOwner(question, action, optionValue != null ? optionValue : providedAnswer);
                case "DEADLINE" -> applyDeadline(action, optionValue != null ? optionValue : providedAnswer);
                case "TASK" -> applyTask(action, providedAnswer != null ? providedAnswer : optionValue);
                default -> throw new ApiException(ErrorCode.COMMON_400, "不支持的追问字段");
            }
            action.setUpdatedAt(now);
            actionMapper.updateById(action);
            appliedActionId = action.getId();
            question.setAppliedTo(String.valueOf(action.getId()));
        }

        question.setStatus("ANSWERED");
        question.setAnswer(optionValue != null ? optionValue : providedAnswer);
        question.setAnsweredAt(now);
        questionMapper.updateById(question);

        var settlement = clarificationService.settle(meeting.getId());
        QuestionDtos.AppliedTo appliedTo = new QuestionDtos.AppliedTo(appliedActionId,
                action == null ? null : action.getOwnerMemberId(),
                action == null ? null : action.getDeadline());
        return new QuestionDtos.AnswerResponse(question.getId(), question.getStatus(), appliedTo, now,
                settlement.status(), settlement.remainingQuestions());
    }

    @Transactional
    public QuestionDtos.SkipResponse skip(Long id, CurrentUser user) {
        ClarifyQuestion question = requireQuestion(id);
        Meeting meeting = meetingService.requireOwned(question.getMeetingId(), user);
        if ("CLARIFYING".equals(meeting.getStatus())) {
            throw new ApiException(ErrorCode.MEETING_006);
        }
        if (!"OPEN".equals(question.getStatus())) {
            throw new ApiException(ErrorCode.QUESTION_001);
        }
        if (question.getActionItemId() != null) {
            requireActionForQuestion(question, user);
        }
        LocalDateTime now = LocalDateTime.now();
        question.setStatus("SKIPPED");
        question.setAnsweredAt(now);
        questionMapper.updateById(question);
        return new QuestionDtos.SkipResponse(question.getId(), question.getStatus(), now);
    }

    private Long applyMissingAction(Meeting meeting, String value, LocalDateTime now) {
        String task = trimToNull(value);
        if (task == null) {
            throw new ApiException(ErrorCode.COMMON_400, "行动项内容不能为空");
        }
        if (task.length() > 500) {
            throw new ApiException(ErrorCode.COMMON_400, "行动项内容不能超过 500 字");
        }
        if (NO_ACTION_ANSWERS.contains(task.toLowerCase(Locale.ROOT))) {
            return null;
        }
        ActionItem action = new ActionItem();
        action.setMeetingId(meeting.getId());
        action.setTask(task);
        action.setStatus("PENDING");
        action.setCreatedAt(now);
        action.setUpdatedAt(now);
        actionMapper.insert(action);
        return action.getId();
    }

    private void applyOwner(ClarifyQuestion question, ActionItem action, String value) {
        String owner = value == null ? null : value.trim();
        if (owner == null || owner.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_400, "负责人不能为空");
        }
        if (owner.length() > 40) {
            throw new ApiException(ErrorCode.COMMON_400, "负责人姓名不能超过 40 字");
        }
        MeetingMember member = findMember(action.getMeetingId(), owner);
        if (member != null) {
            action.setOwnerMemberId(member.getId());
            action.setOwnerName(member.getName());
            action.setOwnerUserId(member.getUserId());
        } else {
            action.setOwnerMemberId(null);
            action.setOwnerName(owner);
            action.setOwnerUserId(null);
        }
    }

    private void applyDeadline(ActionItem action, String value) {
        if (value == null) {
            throw new ApiException(ErrorCode.ACTION_002);
        }
        try {
            action.setDeadline(LocalDate.parse(value));
        } catch (DateTimeParseException ex) {
            throw new ApiException(ErrorCode.ACTION_002);
        }
    }

    private void applyTask(ActionItem action, String value) {
        if (value == null || value.isBlank()) {
            throw new ApiException(ErrorCode.COMMON_400, "任务内容不能为空");
        }
        action.setTask(value.trim());
    }

    private MeetingMember findMember(Long meetingId, String value) {
        try {
            MeetingMember byId = memberMapper.selectById(Long.valueOf(value));
            if (byId != null && meetingId.equals(byId.getMeetingId())) {
                return byId;
            }
        } catch (NumberFormatException ignored) {
            // fall through to name matching
        }
        return memberMapper.selectOne(new LambdaQueryWrapper<MeetingMember>()
                .eq(MeetingMember::getMeetingId, meetingId)
                .and(w -> w.eq(MeetingMember::getName, value).or().eq(MeetingMember::getAlias, value))
                .last("LIMIT 1"));
    }

    private ClarifyQuestion requireQuestion(Long id) {
        ClarifyQuestion question = questionMapper.selectById(id);
        if (question == null) {
            throw new ApiException(ErrorCode.QUESTION_002);
        }
        return question;
    }

    private ActionItem requireActionForQuestion(ClarifyQuestion question, CurrentUser user) {
        ActionItem action = actionMapper.selectById(question.getActionItemId());
        if (action == null) {
            throw new ApiException(ErrorCode.QUESTION_002);
        }
        meetingService.requireOwned(action.getMeetingId(), user);
        return action;
    }

    private QuestionDtos.QuestionView view(ClarifyQuestion question) {
        return new QuestionDtos.QuestionView(question.getId(), question.getActionItemId(), question.getField(),
                question.getPrompt(), readOptions(question.getOptionsJson()), question.getStatus(),
                question.getAnswer(), question.getCreatedAt(), question.getAnsweredAt());
    }

    private List<QuestionDtos.Option> readOptions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
