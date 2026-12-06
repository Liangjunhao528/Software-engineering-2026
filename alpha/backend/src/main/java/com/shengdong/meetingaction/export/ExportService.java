package com.shengdong.meetingaction.export;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import com.shengdong.meetingaction.action.ActionDtos;
import com.shengdong.meetingaction.action.ActionService;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.meeting.MeetingService;
import com.shengdong.meetingaction.minutes.MinutesDtos;
import com.shengdong.meetingaction.minutes.MinutesService;
import com.shengdong.meetingaction.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExportService {
    private static final Map<String, String> HEADINGS = Map.of(
            "TOPIC", "议题",
            "CONCLUSION", "结论",
            "DISPUTE", "争议",
            "PENDING", "待确认"
    );
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final MeetingService meetingService;
    private final MinutesService minutesService;
    private final ActionService actionService;

    public ExportService(MeetingService meetingService, MinutesService minutesService,
                         ActionService actionService) {
        this.meetingService = meetingService;
        this.minutesService = minutesService;
        this.actionService = actionService;
    }

    @Transactional(readOnly = true)
    public ExportDtos.ExportResponse export(Long meetingId, ExportDtos.ExportRequest request,
                                            CurrentUser user) {
        if (!"MARKDOWN".equals(request.format())) {
            throw new ApiException(ErrorCode.EXPORT_001);
        }
        Meeting meeting = meetingService.requireOwned(meetingId, user);
        MinutesDtos.MinutesResponse minutes = minutesService.minutes(meetingId, user);
        ActionDtos.ActionListResponse actions = actionService.list(meetingId, user);
        String content = render(meeting, minutes, actions.items());
        return new ExportDtos.ExportResponse(meeting.getTitle() + "-纪要.md",
                "text/markdown;charset=UTF-8", content);
    }

    private String render(Meeting meeting, MinutesDtos.MinutesResponse minutes,
                          List<ActionDtos.ActionView> actions) {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(meeting.getTitle()).append("\n\n");
        md.append("- 日期：").append(meeting.getMeetingTime().format(DATE)).append('\n');
        md.append("- 时长：").append(meeting.getDurationMin()).append(" 分钟\n\n");
        for (MinutesDtos.Section section : minutes.sections()) {
            md.append("## ").append(HEADINGS.getOrDefault(section.type(), section.title())).append('\n');
            for (MinutesDtos.Item item : section.items()) {
                md.append("- ").append(item.content());
                if (!item.refs().isEmpty()) {
                    md.append(" [").append(String.join(", ", item.refs())).append(']');
                }
                md.append('\n');
            }
            md.append('\n');
        }
        md.append("## 行动项\n");
        for (ActionDtos.ActionView action : actions) {
            md.append("- [").append(action.status()).append("] ").append(action.task());
            md.append(" / ").append(action.ownerName() == null ? "未指定" : action.ownerName());
            md.append(" / ").append(action.deadline() == null ? "未指定" : action.deadline().format(DATE));
            md.append('\n');
        }
        return md.toString();
    }
}
