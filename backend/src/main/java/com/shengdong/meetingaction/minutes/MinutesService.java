package com.shengdong.meetingaction.minutes;

import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.entity.MinutesItem;
import com.shengdong.meetingaction.entity.MinutesSection;
import com.shengdong.meetingaction.entity.TranscriptSegment;
import com.shengdong.meetingaction.mapper.MinutesItemMapper;
import com.shengdong.meetingaction.mapper.MinutesSectionMapper;
import com.shengdong.meetingaction.mapper.TranscriptSegmentMapper;
import com.shengdong.meetingaction.meeting.MeetingService;
import com.shengdong.meetingaction.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MinutesService {
    private final MeetingService meetingService;
    private final MinutesSectionMapper sectionMapper;
    private final MinutesItemMapper itemMapper;
    private final TranscriptSegmentMapper transcriptMapper;
    private final ObjectMapper objectMapper;

    public MinutesService(MeetingService meetingService, MinutesSectionMapper sectionMapper,
                          MinutesItemMapper itemMapper, TranscriptSegmentMapper transcriptMapper,
                          ObjectMapper objectMapper) {
        this.meetingService = meetingService;
        this.sectionMapper = sectionMapper;
        this.itemMapper = itemMapper;
        this.transcriptMapper = transcriptMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public MinutesDtos.MinutesResponse minutes(Long meetingId, CurrentUser user) {
        Meeting meeting = meetingService.requireOwned(meetingId, user);
        if (!"READY".equals(meeting.getStatus()) && !"CLARIFYING".equals(meeting.getStatus())) {
            throw new ApiException(ErrorCode.MEETING_003);
        }
        List<MinutesSection> sections = sectionMapper.selectList(new LambdaQueryWrapper<MinutesSection>()
                .eq(MinutesSection::getMeetingId, meetingId)
                .orderByAsc(MinutesSection::getSeq));
        List<MinutesDtos.Section> views = new ArrayList<>();
        for (MinutesSection section : sections) {
            List<MinutesItem> items = itemMapper.selectList(new LambdaQueryWrapper<MinutesItem>()
                    .eq(MinutesItem::getSectionId, section.getId())
                    .orderByAsc(MinutesItem::getSeq));
            List<MinutesDtos.Item> itemViews = new ArrayList<>();
            for (MinutesItem item : items) {
                itemViews.add(new MinutesDtos.Item(item.getId(), item.getSeq(), item.getContent(),
                        readRefs(item.getRefsJson()), item.getConfidence()));
            }
            views.add(new MinutesDtos.Section(section.getType(), section.getTitle(), section.getSeq(), itemViews));
        }
        return new MinutesDtos.MinutesResponse(meetingId, meeting.getStatus(), views);
    }

    @Transactional(readOnly = true)
    public MinutesDtos.TranscriptResponse transcript(Long meetingId, CurrentUser user) {
        Meeting meeting = meetingService.requireOwned(meetingId, user);
        if (!"READY".equals(meeting.getStatus()) && !"CLARIFYING".equals(meeting.getStatus())) {
            throw new ApiException(ErrorCode.MEETING_003);
        }
        List<TranscriptSegment> segments = transcriptMapper.selectList(
                new LambdaQueryWrapper<TranscriptSegment>()
                        .eq(TranscriptSegment::getMeetingId, meetingId)
                        .orderByAsc(TranscriptSegment::getSeq));
        List<MinutesDtos.TranscriptItem> items = segments.stream()
                .map(s -> new MinutesDtos.TranscriptItem(s.getRefCode(), s.getSpeaker(), s.getContent(),
                        s.getStartMs() == null ? 0 : s.getStartMs()))
                .toList();
        return new MinutesDtos.TranscriptResponse(meetingId, items);
    }

    private List<String> readRefs(String json) {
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
}

