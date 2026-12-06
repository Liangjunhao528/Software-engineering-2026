package com.shengdong.meetingaction.clarification;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shengdong.meetingaction.entity.ActionItem;
import com.shengdong.meetingaction.entity.Meeting;
import com.shengdong.meetingaction.mapper.ActionItemMapper;
import com.shengdong.meetingaction.mapper.ClarifyQuestionMapper;
import com.shengdong.meetingaction.mapper.MeetingMapper;
import com.shengdong.meetingaction.mapper.MeetingMemberMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClarificationServiceTest {
    private final MeetingMapper meetingMapper = mock(MeetingMapper.class);
    private final ActionItemMapper actionMapper = mock(ActionItemMapper.class);
    private final ClarifyQuestionMapper questionMapper = mock(ClarifyQuestionMapper.class);
    private final MeetingMemberMapper memberMapper = mock(MeetingMemberMapper.class);
    private final ClarificationService service = new ClarificationService(
            meetingMapper, actionMapper, questionMapper, memberMapper, new ObjectMapper());

    @Test
    void readyWhenNoOpenQuestionEvenIfActionStillIncomplete() {
        Meeting meeting = new Meeting();
        meeting.setId(1L);
        meeting.setStatus("CLARIFYING");
        ActionItem action = new ActionItem();
        action.setId(10L);
        action.setTask("补数据库索引");
        action.setStatus("PENDING");
        action.setDeadline(LocalDate.now().plusDays(2));

        when(meetingMapper.selectById(1L)).thenReturn(meeting);
        when(questionMapper.selectCount(any())).thenReturn(0L);
        when(actionMapper.selectList(any())).thenReturn(List.of(action));

        ClarificationService.Settlement settlement = service.settle(1L);

        assertThat(settlement.status()).isEqualTo("READY");
        assertThat(settlement.remainingQuestions()).isZero();
        assertThat(settlement.incompleteActions()).isEqualTo(1);
        verify(meetingMapper).updateById(any(Meeting.class));
    }

    @Test
    void staysClarifyingWhileQuestionOpen() {
        Meeting meeting = new Meeting();
        meeting.setId(2L);
        meeting.setStatus("CLARIFYING");

        when(meetingMapper.selectById(2L)).thenReturn(meeting);
        when(questionMapper.selectCount(any())).thenReturn(1L);
        when(actionMapper.selectList(any())).thenReturn(List.of());

        ClarificationService.Settlement settlement = service.settle(2L);

        assertThat(settlement.status()).isEqualTo("CLARIFYING");
        assertThat(settlement.remainingQuestions()).isEqualTo(1);
        verify(meetingMapper, never()).updateById(any(Meeting.class));
    }
}
