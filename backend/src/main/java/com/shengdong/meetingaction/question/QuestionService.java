package com.shengdong.meetingaction.question;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shengdong.meetingaction.action.ActionDtos;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.ClarifyQuestion;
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
    private final ClarifyQuestionMapper questionMapper;
    private final ActionItemMapper actionMapper;
    private final MeetingMemberMapper memberMapper;
    private final MeetingService meetingService;
    private final ObjectMapper objectMapper;

    public QuestionService(ClarifyQuestionMapper questionMapper, ActionItemMapper actionMapper,
                           MeetingMemberMapper memberMapper, MeetingService meetingService,
                           ObjectMapper objectMapper) {
        this.questionMapper = questionMapper;
        this.actionMapper = actionMapper;
        this.memberMapper = memberMapper;
        this.meetingService = meetingService;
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
        ActionItem action = requireActionForQuestion(question, user);
        if (!"OPEN".equals(question.getStatus())) {
            throw new ApiException(ErrorCode.QUESTION_001);
        }
        String providedAnswer = trimToNull(request.getAnswer());
        String optionValue = trimToNull(request.getOptionValue());
        if (providedAnswer == null && optionValue == null) {
            throw new ApiException(ErrorCode.COMMON_400, "answer 与 optionValue 至少传一个");
        }
        switch (question.getField()) {
            case "OWNER_MEMBER_ID" -> applyOwner(question, action, optionValue != null ? optionValue : providedAnswer);
            case "DEADLINE" -> applyDeadline(action, optionValue != null ? optionValue : providedAnswer);
            case "TASK" -> applyTask(action, providedAnswer != null ? providedAnswer : optionValue);
            default -> throw new ApiException(ErrorCode.COMMON_400, "不支持的追问字段");
        }
        LocalDateTime now = LocalDateTime.now();
        action.setUpdatedAt(now);
        actionMapper.updateById(action);

        question.setStatus("ANSWERED");
        question.setAnswer(optionValue != null ? optionValue : providedAnswer);
        question.setAnsweredAt(now);
        question.setAppliedTo(String.valueOf(action.getId()));
        questionMapper.updateById(question);
        return new QuestionDtos.AnswerResponse(question.getId(), question.getStatus(),
                new QuestionDtos.AppliedTo(action.getId(), action.getOwnerMemberId(), action.getDeadline()), now);
    }

    @Transactional
    public QuestionDtos.SkipResponse skip(Long id, CurrentUser user) {
        ClarifyQuestion question = requireQuestion(id);
        requireActionForQuestion(question, user);
        if (!"OPEN".equals(question.getStatus())) {
            throw new ApiException(ErrorCode.QUESTION_001);
        }
        LocalDateTime now = LocalDateTime.now();
        question.setStatus("SKIPPED");
        question.setAnsweredAt(now);
        questionMapper.updateById(question);
        return new QuestionDtos.SkipResponse(question.getId(), question.getStatus(), now);
    }

    private void applyOwner(ClarifyQuestion question, ActionItem action, String value) {
        if (value == null) {
            throw new ApiException(ErrorCode.COMMON_400, "负责人不能为空");
        }
        MeetingMember member = findMember(action.getMeetingId(), value);
        if (member == null) {
            throw new ApiException(ErrorCode.COMMON_400, "负责人不存在");
        }
        action.setOwnerMemberId(member.getId());
        action.setOwnerName(member.getName());
        action.setOwnerUserId(member.getUserId());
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
