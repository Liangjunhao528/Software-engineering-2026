package com.shengdong.meetingaction.agent;

import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.config.AgentProperties;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.AgentRun;
import com.shengdong.meetingaction.entity.ClarifyQuestion;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.entity.MinutesItem;
import com.shengdong.meetingaction.entity.MinutesSection;
import com.shengdong.meetingaction.entity.TranscriptSegment;
import com.shengdong.meetingaction.mapper.ActionItemMapper;
import com.shengdong.meetingaction.mapper.AgentRunMapper;
import com.shengdong.meetingaction.mapper.ClarifyQuestionMapper;
import com.shengdong.meetingaction.mapper.MeetingMapper;
import com.shengdong.meetingaction.mapper.MinutesItemMapper;
import com.shengdong.meetingaction.mapper.MinutesSectionMapper;
import com.shengdong.meetingaction.mapper.TranscriptSegmentMapper;
import com.shengdong.meetingaction.meeting.MeetingService;
import com.shengdong.meetingaction.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AgentService {
    private final MeetingService meetingService;
    private final MeetingMapper meetingMapper;
    private final TranscriptSegmentMapper transcriptMapper;
    private final MinutesSectionMapper sectionMapper;
    private final MinutesItemMapper itemMapper;
    private final ActionItemMapper actionMapper;
    private final ClarifyQuestionMapper questionMapper;
    private final AgentRunMapper runMapper;
    private final AgentOrchestrator orchestrator;
    private final AgentProperties agentProperties;
    private final TransactionTemplate transactionTemplate;

    public AgentService(MeetingService meetingService, MeetingMapper meetingMapper,
                        TranscriptSegmentMapper transcriptMapper, MinutesSectionMapper sectionMapper,
                        MinutesItemMapper itemMapper, ActionItemMapper actionMapper,
                        ClarifyQuestionMapper questionMapper, AgentRunMapper runMapper,
                        AgentOrchestrator orchestrator, AgentProperties agentProperties,
                        TransactionTemplate transactionTemplate) {
        this.meetingService = meetingService;
        this.meetingMapper = meetingMapper;
        this.transcriptMapper = transcriptMapper;
        this.sectionMapper = sectionMapper;
        this.itemMapper = itemMapper;
        this.actionMapper = actionMapper;
        this.questionMapper = questionMapper;
        this.runMapper = runMapper;
        this.orchestrator = orchestrator;
        this.agentProperties = agentProperties;
        this.transactionTemplate = transactionTemplate;
    }

    public AgentDtos.ProcessResponse start(Long meetingId, CurrentUser user) {
        Meeting meeting = meetingService.requireOwned(meetingId, user);
        if ("PROCESSING".equals(meeting.getStatus()) || "READY".equals(meeting.getStatus())
                || "CLARIFYING".equals(meeting.getStatus())) {
            throw new ApiException(ErrorCode.MEETING_005);
        }
        AgentRun run = transactionTemplate.execute(status -> {
            clearAnalysis(meetingId);
            Meeting update = new Meeting();
            update.setId(meetingId);
            update.setStatus("PROCESSING");
            update.setUpdatedAt(LocalDateTime.now());
            meetingMapper.updateById(update);

            AgentRun entity = new AgentRun();
            entity.setMeetingId(meetingId);
            entity.setStatus("QUEUED");
            entity.setStage("QUEUED");
            entity.setModel(agentProperties.getMode());
            entity.setStartedAt(LocalDateTime.now());
            runMapper.insert(entity);
            return entity;
        });
        if (run == null) {
            throw new ApiException(ErrorCode.COMMON_500);
        }
        orchestrator.run(meetingId, run.getId());
        return new AgentDtos.ProcessResponse(meetingId, run.getId(), "PROCESSING");
    }

    public AgentDtos.ProgressResponse progress(Long meetingId, CurrentUser user) {
        Meeting meeting = meetingService.requireOwned(meetingId, user);
        AgentRun run = runMapper.selectOne(new LambdaQueryWrapper<AgentRun>()
                .eq(AgentRun::getMeetingId, meetingId)
                .orderByDesc(AgentRun::getId)
                .last("limit 1"));
        String status = meeting.getStatus();
        String stage = run == null ? "QUEUED" : run.getStage();
        long elapsed = orchestrator.elapsedMillis(run);
        return new AgentDtos.ProgressResponse(meetingId, run == null ? null : run.getId(), status, stage,
                elapsed, "READY".equals(meeting.getStatus()), "CLARIFYING".equals(meeting.getStatus()),
                "FAILED".equals(meeting.getStatus()), run == null ? null : run.getErrorCode());
    }

    private void clearAnalysis(Long meetingId) {
        List<MinutesSection> sections = sectionMapper.selectList(new LambdaQueryWrapper<MinutesSection>()
                .eq(MinutesSection::getMeetingId, meetingId));
        for (MinutesSection section : sections) {
            itemMapper.delete(new LambdaQueryWrapper<MinutesItem>()
                    .eq(MinutesItem::getSectionId, section.getId()));
        }
        sectionMapper.delete(new LambdaQueryWrapper<MinutesSection>()
                .eq(MinutesSection::getMeetingId, meetingId));
        actionMapper.delete(new LambdaQueryWrapper<ActionItem>()
                .eq(ActionItem::getMeetingId, meetingId));
        questionMapper.delete(new LambdaQueryWrapper<ClarifyQuestion>()
                .eq(ClarifyQuestion::getMeetingId, meetingId));
        transcriptMapper.delete(new LambdaQueryWrapper<TranscriptSegment>()
                .eq(TranscriptSegment::getMeetingId, meetingId));
    }
}
