package com.shengdong.meetingaction.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.shengdong.meetingaction.entity.MeetingMember;
import com.shengdong.meetingaction.entity.TranscriptSegment;
import org.junit.jupiter.api.Test;

class AgentValidationServiceTest {

    @Test
    void normalizesFourSectionsAndKeepsCustomOwnerWithoutOwnerQuestion() {
        MeetingMember member = new MeetingMember();
        member.setId(11L);
        member.setName("梁峻豪");
        member.setAlias("小梁");

        TranscriptSegment segment = new TranscriptSegment();
        segment.setRefCode("P1");

        List<AgentResult.AgentSection> sections = new ArrayList<>();
        for (String type : List.of("TOPIC", "CONCLUSION", "DISPUTE", "PENDING")) {
            sections.add(new AgentResult.AgentSection(type, type, 1,
                    List.of(new AgentResult.AgentItem(type + "内容", List.of("P1"), BigDecimal.valueOf(0.9)))));
        }
        AgentResult result = new AgentResult(sections,
                List.of(new AgentResult.AgentAction("整理接口文档", "不存在的人", null, "P1")),
                List.of());

        NormalizedAgentResult normalized = new AgentValidationService()
                .normalize(result, List.of(member), List.of(segment));

        assertEquals(4, normalized.sections().size());
        assertEquals(1, normalized.actions().size());
        assertNull(normalized.actions().get(0).ownerMemberId());
        assertEquals("不存在的人", normalized.actions().get(0).ownerName());
        assertEquals(1, normalized.questions().size());
        assertEquals("DEADLINE", normalized.questions().get(0).field());
        assertTrue(normalized.actions().get(0).sourceRef().equals("P1"));
    }

    @Test
    void generatesMissingActionQuestionWhenConclusionHasNoAction() {
        TranscriptSegment segment = new TranscriptSegment();
        segment.setRefCode("P1");

        List<AgentResult.AgentSection> sections = new ArrayList<>();
        for (String type : List.of("TOPIC", "CONCLUSION", "DISPUTE", "PENDING")) {
            sections.add(new AgentResult.AgentSection(type, type, 1,
                    List.of(new AgentResult.AgentItem(type + "内容", List.of("P1"), BigDecimal.valueOf(0.9)))));
        }
        AgentResult result = new AgentResult(sections, List.of(), List.of());

        NormalizedAgentResult normalized = new AgentValidationService()
                .normalize(result, List.of(), List.of(segment));

        assertTrue(normalized.actions().isEmpty());
        assertEquals(1, normalized.questions().size());
        assertEquals("MISSING_ACTION", normalized.questions().get(0).field());
        assertEquals(-1, normalized.questions().get(0).actionIndex());
        assertTrue(normalized.questions().get(0).options().isEmpty());
        assertTrue(normalized.questions().get(0).prompt().contains("结论"));
    }

    @Test
    void stillGeneratesOwnerQuestionWhenMeetingHasNoMembers() {
        TranscriptSegment segment = new TranscriptSegment();
        segment.setRefCode("P1");

        List<AgentResult.AgentSection> sections = new ArrayList<>();
        for (String type : List.of("TOPIC", "CONCLUSION", "DISPUTE", "PENDING")) {
            sections.add(new AgentResult.AgentSection(type, type, 1,
                    List.of(new AgentResult.AgentItem(type + "内容", List.of("P1"), BigDecimal.valueOf(0.9)))));
        }
        AgentResult result = new AgentResult(sections,
                List.of(new AgentResult.AgentAction("整理接口文档", null, null, "P1")),
                List.of());

        NormalizedAgentResult normalized = new AgentValidationService()
                .normalize(result, List.of(), List.of(segment));

        assertEquals(1, normalized.actions().size());
        assertNull(normalized.actions().get(0).ownerName());
        assertEquals(2, normalized.questions().size());
        assertEquals("OWNER_MEMBER_ID", normalized.questions().get(0).field());
        assertTrue(normalized.questions().get(0).options().isEmpty());
        assertEquals("DEADLINE", normalized.questions().get(1).field());
    }
}
