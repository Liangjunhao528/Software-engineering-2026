package com.shengdong.meetingaction.agent;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.AgentRun;
import com.shengdong.meetingaction.entity.ClarifyQuestion;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.entity.MeetingMember;
import com.shengdong.meetingaction.entity.MinutesItem;
import com.shengdong.meetingaction.entity.MinutesSection;
import com.shengdong.meetingaction.entity.TranscriptSegment;
import com.shengdong.meetingaction.mapper.ActionItemMapper;
import com.shengdong.meetingaction.mapper.AgentRunMapper;
import com.shengdong.meetingaction.mapper.ClarifyQuestionMapper;
import com.shengdong.meetingaction.mapper.MeetingMapper;
import com.shengdong.meetingaction.mapper.MeetingMemberMapper;
import com.shengdong.meetingaction.mapper.MinutesItemMapper;
import com.shengdong.meetingaction.mapper.MinutesSectionMapper;
import com.shengdong.meetingaction.mapper.TranscriptSegmentMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class AgentOrchestrator {
    private static final Logger log = LoggerFactory.getLogger(AgentOrchestrator.class);

    private final MeetingMapper meetingMapper;
    private final MeetingMemberMapper memberMapper;
    private final TranscriptSegmentMapper transcriptMapper;
    private final MinutesSectionMapper sectionMapper;
    private final MinutesItemMapper itemMapper;
    private final ActionItemMapper actionMapper;
    private final ClarifyQuestionMapper questionMapper;
    private final AgentRunMapper runMapper;
    private final TranscriptCleaner cleaner;
    private final AgentClientRouter router;
    private final RuleAgentClient ruleAgentClient;
    private final AgentValidationService validationService;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    public AgentOrchestrator(MeetingMapper meetingMapper, MeetingMemberMapper memberMapper,
                             TranscriptSegmentMapper transcriptMapper, MinutesSectionMapper sectionMapper,
                             MinutesItemMapper itemMapper, ActionItemMapper actionMapper,
                             ClarifyQuestionMapper questionMapper, AgentRunMapper runMapper,
                             TranscriptCleaner cleaner, AgentClientRouter router,
                             RuleAgentClient ruleAgentClient, AgentValidationService validationService,
                             TransactionTemplate transactionTemplate, ObjectMapper objectMapper) {
        this.meetingMapper = meetingMapper;
        this.memberMapper = memberMapper;
        this.transcriptMapper = transcriptMapper;
        this.sectionMapper = sectionMapper;
        this.itemMapper = itemMapper;
        this.actionMapper = actionMapper;
        this.questionMapper = questionMapper;
        this.runMapper = runMapper;
        this.cleaner = cleaner;
        this.router = router;
        this.ruleAgentClient = ruleAgentClient;
        this.validationService = validationService;
        this.transactionTemplate = transactionTemplate;
        this.objectMapper = objectMapper;
    }

    @Async("agentExecutor")
    public void run(Long meetingId, Long runId) {
        Meeting meeting = meetingMapper.selectById(meetingId);
        if (meeting == null) {
            return;
        }
        try {
            updateRun(runId, "RUNNING", "CLEANING", null);
            List<TranscriptSegment> transcript = cleaner.clean(meetingId, meeting.getRawText());
            transactionTemplate.executeWithoutResult(status -> {
                for (TranscriptSegment segment : transcript) {
                    transcriptMapper.insert(segment);
                }
            });

            List<MeetingMember> members = memberMapper.selectList(new LambdaQueryWrapper<MeetingMember>()
                    .eq(MeetingMember::getMeetingId, meetingId).orderByAsc(MeetingMember::getId));
            List<String> memberNames = members.stream().map(MeetingMember::getName).toList();
            AgentRequest request = new AgentRequest(meeting.getTitle(), meeting.getRawText(),
                    meeting.getMeetingTime(), memberNames, transcript);

            updateRun(runId, "RUNNING", "MINUTES", null);
            NormalizedAgentResult normalized = callWithFallback(request, members);
            updateRun(runId, "RUNNING", "ACTIONS", null);
            persist(meetingId, runId, normalized);
        } catch (AgentValidationException ex) {
            log.warn("Agent validation failed meeting={} run={}: {}", meetingId, runId, ex.getMessage());
            fail(meetingId, runId, "AGENT_002");
        } catch (Exception ex) {
            log.error("Agent run failed meeting={} run={}", meetingId, runId, ex);
            fail(meetingId, runId, "AGENT_001");
        }
    }

    private NormalizedAgentResult callWithFallback(AgentRequest request, List<MeetingMember> members) {
        try {
            AgentResult primary = router.call(request);
            return validationService.normalize(primary, members, request.transcript());
        } catch (Exception first) {
            log.warn("Primary agent result invalid, fallback to rule: {}", first.getMessage());
            AgentResult fallback = ruleAgentClient.call(request);
            return validationService.normalize(fallback, members, request.transcript());
        }
    }

    private void persist(Long meetingId, Long runId, NormalizedAgentResult result) {
        transactionTemplate.executeWithoutResult(status -> {
            List<Long> actionIds = new ArrayList<>();
            for (NormalizedAgentResult.Action action : result.actions()) {
                ActionItem entity = new ActionItem();
                entity.setMeetingId(meetingId);
                entity.setTask(action.task());
                entity.setOwnerMemberId(action.ownerMemberId());
                entity.setOwnerName(action.ownerName());
                entity.setOwnerUserId(action.ownerUserId());
                entity.setDeadline(action.deadline());
                entity.setStatus("PENDING");
                entity.setSourceRef(action.sourceRef());
                entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
                actionMapper.insert(entity);
                actionIds.add(entity.getId());
            }

            for (NormalizedAgentResult.Section section : result.sections()) {
                MinutesSection sectionEntity = new MinutesSection();
                sectionEntity.setMeetingId(meetingId);
                sectionEntity.setType(section.type());
                sectionEntity.setTitle(section.title());
                sectionEntity.setSeq(section.seq());
                sectionMapper.insert(sectionEntity);
                int itemSeq = 0;
                for (NormalizedAgentResult.Item item : section.items()) {
                    itemSeq++;
                    MinutesItem itemEntity = new MinutesItem();
                    itemEntity.setSectionId(sectionEntity.getId());
                    itemEntity.setSeq(itemSeq);
                    itemEntity.setContent(item.content());
                    itemEntity.setRefsJson(writeJson(item.refs()));
                    itemEntity.setConfidence(item.confidence());
                    itemMapper.insert(itemEntity);
                }
            }

            for (NormalizedAgentResult.Question question : result.questions()) {
                ClarifyQuestion entity = new ClarifyQuestion();
                entity.setMeetingId(meetingId);
                entity.setActionItemId(question.actionIndex() >= 0
                        ? actionIds.get(question.actionIndex()) : null);
                entity.setField(question.field());
                entity.setPrompt(question.prompt());
                entity.setOptionsJson(writeJson(question.options()));
                entity.setStatus("OPEN");
                entity.setCreatedAt(LocalDateTime.now());
                questionMapper.insert(entity);
            }

            Meeting update = new Meeting();
            update.setId(meetingId);
            // 有追问时停在 CLARIFYING：纪要和行动项已落库，但用户补全前不算完成。
            update.setStatus(result.questions().isEmpty() ? "READY" : "CLARIFYING");
            update.setUpdatedAt(LocalDateTime.now());
            meetingMapper.updateById(update);

            updateRun(runId, "SUCCESS", "DONE", null);
        });
    }

    private void fail(Long meetingId, Long runId, String errorCode) {
        try {
            transactionTemplate.executeWithoutResult(status -> {
                Meeting update = new Meeting();
                update.setId(meetingId);
                update.setStatus("FAILED");
                update.setUpdatedAt(LocalDateTime.now());
                meetingMapper.updateById(update);
                updateRun(runId, "FAILED", "DONE", errorCode);
            });
        } catch (Exception ex) {
            log.error("Failed to persist agent failure meeting={}", meetingId, ex);
        }
    }

    private void updateRun(Long runId, String status, String stage, String errorCode) {
        AgentRun update = new AgentRun();
        update.setId(runId);
        update.setStatus(status);
        update.setStage(stage);
        update.setErrorCode(errorCode);
        if ("SUCCESS".equals(status) || "FAILED".equals(status)) {
            update.setFinishedAt(LocalDateTime.now());
        }
        runMapper.updateById(update);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("JSON 序列化失败", ex);
        }
    }

    public long elapsedMillis(AgentRun run) {
        if (run == null || run.getStartedAt() == null) {
            return 0;
        }
        LocalDateTime end = run.getFinishedAt() == null ? LocalDateTime.now() : run.getFinishedAt();
        return Math.max(0, Duration.between(run.getStartedAt(), end).toMillis());
    }
}
