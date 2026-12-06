package com.shengdong.meetingaction.meeting;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.common.PageResponse;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.entity.MeetingMember;
import com.shengdong.meetingaction.entity.SysUser;
import com.shengdong.meetingaction.mapper.ActionItemMapper;
import com.shengdong.meetingaction.mapper.MeetingMapper;
import com.shengdong.meetingaction.mapper.MeetingMemberMapper;
import com.shengdong.meetingaction.mapper.SysUserMapper;
import com.shengdong.meetingaction.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MeetingService {
    private static final Pattern SPEAKER_LINE =
            Pattern.compile("(?m)^\\s*([^\\s:：]{1,20})\\s*[:：]\\s*(.+)$");
    private static final Set<String> STATUSES =
            Set.of("DRAFT", "PROCESSING", "CLARIFYING", "READY", "FAILED");

    private final MeetingMapper meetingMapper;
    private final MeetingMemberMapper memberMapper;
    private final ActionItemMapper actionMapper;
    private final SysUserMapper userMapper;

    public MeetingService(MeetingMapper meetingMapper, MeetingMemberMapper memberMapper,
                          ActionItemMapper actionMapper, SysUserMapper userMapper) {
        this.meetingMapper = meetingMapper;
        this.memberMapper = memberMapper;
        this.actionMapper = actionMapper;
        this.userMapper = userMapper;
    }

    @Transactional
    public CreateOutcome create(MeetingDtos.MeetingCreateRequest request, CurrentUser user) {
        String title = request.title() == null ? "" : request.title().trim();
        String rawText = request.rawText() == null ? "" : request.rawText().trim();
        if (title.isEmpty() || title.length() > 120 || rawText.length() < 20 || rawText.length() > 20000) {
            throw new ApiException(ErrorCode.MEETING_001);
        }
        Meeting existing = meetingMapper.selectOne(new LambdaQueryWrapper<Meeting>()
                .eq(Meeting::getCreatedBy, user.id())
                .eq(Meeting::getTitle, title)
                .eq(Meeting::getMeetingTime, request.meetingDate())
                .eq(Meeting::getDurationMin, request.durationMin())
                .eq(Meeting::getRawText, rawText)
                .ge(Meeting::getCreatedAt, LocalDateTime.now().minusSeconds(60))
                .orderByDesc(Meeting::getId)
                .last("limit 1"));
        if (existing != null) {
            return new CreateOutcome(new MeetingDtos.MeetingCreateResponse(existing.getId(), existing.getStatus()), true);
        }
        Meeting meeting = new Meeting();
        meeting.setTitle(title);
        meeting.setMeetingTime(request.meetingDate());
        meeting.setDurationMin(request.durationMin());
        meeting.setStatus("DRAFT");
        meeting.setCreatedBy(user.id());
        meeting.setRawText(rawText);
        meeting.setCreatedAt(LocalDateTime.now());
        meeting.setUpdatedAt(LocalDateTime.now());
        meetingMapper.insert(meeting);

        List<MeetingDtos.MemberRequest> members = request.members();
        if (members == null || members.isEmpty()) {
            members = deriveMembers(rawText);
        }
        insertMembers(meeting.getId(), members);
        return new CreateOutcome(new MeetingDtos.MeetingCreateResponse(meeting.getId(), meeting.getStatus()), false);
    }

    public record CreateOutcome(MeetingDtos.MeetingCreateResponse response, boolean replayed) {
    }

    @Transactional(readOnly = true)
    public PageResponse<MeetingDtos.MeetingListItem> list(CurrentUser user, int page, int size, String status) {
        if (page < 1 || size < 1 || size > 100) {
            throw new ApiException(ErrorCode.COMMON_400, "page 与 size 不合法");
        }
        if (status != null && !status.isBlank() && !STATUSES.contains(status)) {
            throw new ApiException(ErrorCode.COMMON_400, "会议状态不合法");
        }
        LambdaQueryWrapper<Meeting> wrapper = new LambdaQueryWrapper<Meeting>()
                .eq(Meeting::getCreatedBy, user.id())
                .orderByDesc(Meeting::getMeetingTime)
                .orderByDesc(Meeting::getId);
        if (status != null && !status.isBlank()) {
            wrapper.eq(Meeting::getStatus, status);
        }
        Page<Meeting> result = meetingMapper.selectPage(new Page<>(page, size), wrapper);
        List<MeetingDtos.MeetingListItem> items = new ArrayList<>();
        for (Meeting meeting : result.getRecords()) {
            long actionCount = actionMapper.selectCount(new LambdaQueryWrapper<ActionItem>()
                    .eq(ActionItem::getMeetingId, meeting.getId()));
            long pendingCount = actionMapper.selectCount(new LambdaQueryWrapper<ActionItem>()
                    .eq(ActionItem::getMeetingId, meeting.getId())
                    .eq(ActionItem::getStatus, "PENDING"));
            items.add(new MeetingDtos.MeetingListItem(meeting.getId(), meeting.getTitle(),
                    meeting.getMeetingTime(), meeting.getDurationMin(), meeting.getStatus(),
                    actionCount, pendingCount, meeting.getCreatedAt()));
        }
        return new PageResponse<>(items, result.getTotal(), page, size);
    }

    @Transactional(readOnly = true)
    public MeetingDtos.MeetingDetail detail(Long meetingId, CurrentUser user) {
        Meeting meeting = requireOwned(meetingId, user);
        List<MeetingMember> members = memberMapper.selectList(new LambdaQueryWrapper<MeetingMember>()
                .eq(MeetingMember::getMeetingId, meetingId)
                .orderByAsc(MeetingMember::getId));
        List<MeetingDtos.MemberView> memberViews = members.stream()
                .map(m -> new MeetingDtos.MemberView(m.getId(), m.getName(), m.getAlias(), m.getUserId()))
                .toList();
        return new MeetingDtos.MeetingDetail(meeting.getId(), meeting.getTitle(),
                meeting.getMeetingTime(), meeting.getDurationMin(), meeting.getStatus(),
                meeting.getRawText(), memberViews, meeting.getCreatedAt(), meeting.getUpdatedAt());
    }

    @Transactional(readOnly = true)
    public Meeting requireOwned(Long meetingId, CurrentUser user) {
        Meeting meeting = meetingMapper.selectById(meetingId);
        if (meeting == null || !meeting.getCreatedBy().equals(user.id())) {
            throw new ApiException(ErrorCode.MEETING_004);
        }
        return meeting;
    }

    private void insertMembers(Long meetingId, List<MeetingDtos.MemberRequest> members) {
        Set<String> seen = new LinkedHashSet<>();
        int count = 0;
        for (MeetingDtos.MemberRequest member : members) {
            if (member == null || member.name() == null || member.name().trim().isEmpty()
                    || member.name().trim().length() > 40) {
                throw new ApiException(ErrorCode.MEETING_002);
            }
            String name = member.name().trim();
            if (!seen.add(name)) {
                continue;
            }
            if (++count > 50) {
                throw new ApiException(ErrorCode.MEETING_002);
            }
            MeetingMember entity = new MeetingMember();
            entity.setMeetingId(meetingId);
            entity.setName(name);
            entity.setAlias(member.alias() == null || member.alias().isBlank() ? null : member.alias().trim());
            SysUser linked = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getDisplayName, name).last("limit 1"));
            entity.setUserId(linked == null ? null : linked.getId());
            memberMapper.insert(entity);
        }
        if (count == 0) {
            throw new ApiException(ErrorCode.MEETING_002);
        }
    }

    private List<MeetingDtos.MemberRequest> deriveMembers(String rawText) {
        Set<String> names = new LinkedHashSet<>();
        Matcher matcher = SPEAKER_LINE.matcher(rawText);
        while (matcher.find()) {
            String name = matcher.group(1).trim();
            if (!name.isEmpty() && name.length() <= 20) {
                names.add(name);
            }
        }
        List<MeetingDtos.MemberRequest> members = new ArrayList<>();
        names.forEach(name -> members.add(new MeetingDtos.MemberRequest(name, null)));
        return members;
    }
}
