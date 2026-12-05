package com.shengdong.meetingaction.agent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AgentResult(List<AgentSection> sections, List<AgentAction> actions,
                          List<AgentQuestion> questions) {

    public record AgentSection(String type, String title, Integer seq, List<AgentItem> items) {
    }

    public record AgentItem(String content, List<String> refs, BigDecimal confidence) {
    }

    public record AgentAction(String task, String ownerName, LocalDate deadline, String sourceRef) {
    }

    public record AgentQuestion(Integer actionIndex, String field, String prompt,
                                List<AgentOption> options) {
    }

    public record AgentOption(String value, String label) {
    }
}
