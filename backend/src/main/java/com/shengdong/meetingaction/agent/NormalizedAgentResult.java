package com.shengdong.meetingaction.agent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.shengdong.meetingaction.entity.MeetingMember;
import com.shengdong.meetingaction.entity.TranscriptSegment;

public record NormalizedAgentResult(List<Section> sections, List<Action> actions, List<Question> questions) {

    public record Section(String type, String title, int seq, List<Item> items) {
    }

    public record Item(String content, List<String> refs, BigDecimal confidence) {
    }

    public record Action(String task, Long ownerMemberId, String ownerName, Long ownerUserId,
                         LocalDate deadline, String sourceRef) {
    }

    public record Question(int actionIndex, String field, String prompt, List<AgentResult.AgentOption> options) {
    }
}
