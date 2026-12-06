package com.shengdong.meetingaction.clarification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.ClarifyQuestion;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.entity.MeetingMember;
import com.shengdong.meetingaction.mapper.ActionItemMapper;
import com.shengdong.meetingaction.mapper.ClarifyQuestionMapper;
import com.shengdong.meetingaction.mapper.MeetingMapper;
import com.shengdong.meetingaction.mapper.MeetingMemberMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 会议补全闸门：有 OPEN 追问或活跃行动项缺负责人/截止时间时，会议停在 CLARIFYING；
 * 全部补全后才允许推进到 READY。
 */
@Service
public class ClarificationService {
    private final MeetingMapper meetingMapper;
    private final ActionItemMapper actionMapper;
    private final ClarifyQuestionMapper questionMapper;
    private final MeetingMemberMapper memberMapper;
    private final ObjectMapper objectMapper;

    public ClarificationService(MeetingMapper meetingMapper, ActionItemMapper actionMapper,
                                ClarifyQuestionMapper questionMapper, MeetingMemberMapper memberMapper,
                                ObjectMapper objectMapper) {
        this.meetingMapper = meetingMapper;
        this.actionMapper = actionMapper;
        this.questionMapper = questionMapper;
        this.memberMapper = memberMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Settlement settle(Long meetingId) {
        Meeting meeting = meetingMapper.selectById(meetingId);
        if (meeting == null) {
            return new Settlement(null, 0, 0, 0);
        }
        if (!"CLARIFYING".equals(meeting.getStatus())) {
            return new Settlement(meeting.getStatus(), countOpen(meetingId), 0, 0);
        }
        int created = ensureMissingFieldQuestions(meetingId);
        long open = countOpen(meetingId);
        long incomplete = countIncompleteActions(meetingId);
        String status = open == 0 && incomplete == 0 ? "READY" : "CLARIFYING";
        if (!status.equals(meeting.getStatus())) {
            Meeting update = new Meeting();
            update.setId(meetingId);
            update.setStatus(status);
            update.setUpdatedAt(LocalDateTime.now());
            meetingMapper.updateById(update);
        }
        return new Settlement(status, open, incomplete, created);
    }

    @Transactional
    public int ensureMissingFieldQuestions(Long meetingId) {
        List<ActionItem> actions = activeActions(meetingId);
        List<MeetingMember> members = memberMapper.selectList(new LambdaQueryWrapper<MeetingMember>()
                .eq(MeetingMember::getMeetingId, meetingId)
                .orderByAsc(MeetingMember::getId));
        int created = 0;
        for (ActionItem action : actions) {
            if (isBlank(action.getOwnerName()) && !hasOpenQuestion(meetingId, action.getId(), "OWNER_MEMBER_ID")) {
                List<QuestionOption> options = new ArrayList<>();
                for (MeetingMember member : members) {
                    options.add(new QuestionOption(String.valueOf(member.getId()), member.getName()));
                }
                insert(meetingId, action.getId(), "OWNER_MEMBER_ID",
                        "「" + action.getTask() + "」由谁负责？", options);
                created++;
            }
            if (action.getDeadline() == null && !hasOpenQuestion(meetingId, action.getId(), "DEADLINE")) {
                insert(meetingId, action.getId(), "DEADLINE",
                        "「" + action.getTask() + "」的截止时间？", List.of());
                created++;
            }
        }
        return created;
    }

    public long countOpen(Long meetingId) {
        return questionMapper.selectCount(new LambdaQueryWrapper<ClarifyQuestion>()
                .eq(ClarifyQuestion::getMeetingId, meetingId)
                .eq(ClarifyQuestion::getStatus, "OPEN"));
    }

    public long countIncompleteActions(Long meetingId) {
        return activeActions(meetingId).stream()
                .filter(action -> isBlank(action.getOwnerName()) || action.getDeadline() == null)
                .count();
    }

    private List<ActionItem> activeActions(Long meetingId) {
        return actionMapper.selectList(new LambdaQueryWrapper<ActionItem>()
                .eq(ActionItem::getMeetingId, meetingId)
                .notIn(ActionItem::getStatus, "DONE", "CANCELLED")
                .orderByAsc(ActionItem::getId));
    }

    private boolean hasOpenQuestion(Long meetingId, Long actionItemId, String field) {
        return questionMapper.selectCount(new LambdaQueryWrapper<ClarifyQuestion>()
                .eq(ClarifyQuestion::getMeetingId, meetingId)
                .eq(ClarifyQuestion::getActionItemId, actionItemId)
                .eq(ClarifyQuestion::getField, field)
                .eq(ClarifyQuestion::getStatus, "OPEN")) > 0;
    }

    private void insert(Long meetingId, Long actionItemId, String field, String prompt,
                        List<QuestionOption> options) {
        ClarifyQuestion entity = new ClarifyQuestion();
        entity.setMeetingId(meetingId);
        entity.setActionItemId(actionItemId);
        entity.setField(field);
        entity.setPrompt(prompt);
        entity.setOptionsJson(writeJson(options));
        entity.setStatus("OPEN");
        entity.setCreatedAt(LocalDateTime.now());
        questionMapper.insert(entity);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("追问选项序列化失败", ex);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public record QuestionOption(String value, String label) {
    }

    public record Settlement(String status, long remainingQuestions, long incompleteActions,
                             int createdQuestions) {
    }
}
