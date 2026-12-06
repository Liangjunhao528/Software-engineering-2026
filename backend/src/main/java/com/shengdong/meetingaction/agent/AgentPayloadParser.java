package com.shengdong.meetingaction.agent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

@Component
public class AgentPayloadParser {

    public AgentResult parse(JsonNode root, AgentRequest request) {
        Set<String> availableRefs = new LinkedHashSet<>();
        request.transcript().forEach(s -> availableRefs.add(s.getRefCode()));
        List<String> memberNames = request.memberNames() == null ? List.of() : request.memberNames();

        List<AgentResult.AgentSection> sections = new ArrayList<>();
        int sectionSeq = 0;
        for (JsonNode sectionNode : root.path("sections")) {
            sectionSeq++;
            String type = sectionNode.path("type").asText();
            List<AgentResult.AgentItem> items = new ArrayList<>();
            for (JsonNode itemNode : sectionNode.path("items")) {
                List<String> refs = new ArrayList<>();
                for (JsonNode refNode : itemNode.path("refs")) {
                    String ref = refNode.asText();
                    if (availableRefs.contains(ref)) {
                        refs.add(ref);
                    }
                }
                if (refs.isEmpty() && !availableRefs.isEmpty()) {
                    refs.add(availableRefs.iterator().next());
                }
                double confidence = itemNode.path("confidence").asDouble(0.8);
                items.add(new AgentResult.AgentItem(itemNode.path("content").asText(), refs,
                        BigDecimal.valueOf(Math.max(0, Math.min(1, confidence)))));
            }
            sections.add(new AgentResult.AgentSection(type, title(type), sectionSeq, items));
        }

        List<AgentResult.AgentAction> actions = new ArrayList<>();
        for (JsonNode actionNode : root.path("actions")) {
            String ownerName = actionNode.path("ownerName").isNull() ? null : actionNode.path("ownerName").asText();
            String matched = memberNames.stream().filter(n -> n.equals(ownerName)).findFirst().orElse(null);
            String deadlineText = actionNode.path("deadline").isNull() ? null : actionNode.path("deadline").asText();
            LocalDate deadline = null;
            try {
                deadline = deadlineText == null ? null : LocalDate.parse(deadlineText);
            } catch (Exception ignored) {
                deadline = null;
            }
            actions.add(new AgentResult.AgentAction(actionNode.path("task").asText(), matched, deadline,
                    actionNode.path("sourceRef").asText()));
        }

        List<AgentResult.AgentQuestion> questions = new ArrayList<>();
        for (JsonNode questionNode : root.path("questions")) {
            String field = questionNode.path("field").asText();
            List<AgentResult.AgentOption> options = new ArrayList<>();
            for (JsonNode optionNode : questionNode.path("options")) {
                String value = optionNode.asText();
                if ("OWNER_MEMBER_ID".equals(field)) {
                    if (memberNames.contains(value)) {
                        options.add(new AgentResult.AgentOption(value, value));
                    }
                } else if ("DEADLINE".equals(field)) {
                    try {
                        LocalDate.parse(value);
                        options.add(new AgentResult.AgentOption(value, value));
                    } catch (Exception ignored) {
                        // ignore non-date option such as "下周"
                    }
                } else {
                    options.add(new AgentResult.AgentOption(value, value));
                }
            }
            boolean meetingLevel = "MISSING_ACTION".equals(field);
            boolean answerNeedsFreeText = "OWNER_MEMBER_ID".equals(field)
                    || "DEADLINE".equals(field) || meetingLevel;
            if (!options.isEmpty() || answerNeedsFreeText) {
                int actionIndex = meetingLevel ? -1 : questionNode.path("actionIndex").asInt();
                questions.add(new AgentResult.AgentQuestion(actionIndex,
                        field, questionNode.path("prompt").asText(), options));
            }
        }
        return new AgentResult(sections, actions, questions);
    }

    private String title(String type) {
        return switch (type) {
            case "TOPIC" -> "议题";
            case "CONCLUSION" -> "结论";
            case "DISPUTE" -> "分歧";
            case "PENDING" -> "待办";
            default -> type;
        };
    }
}
