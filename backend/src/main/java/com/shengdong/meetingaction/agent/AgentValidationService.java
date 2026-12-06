package com.shengdong.meetingaction.agent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.shengdong.meetingaction.entity.MeetingMember;
import com.shengdong.meetingaction.entity.TranscriptSegment;
import org.springframework.stereotype.Component;

@Component
public class AgentValidationService {
    private static final List<String> SECTION_ORDER = List.of("TOPIC", "CONCLUSION", "DISPUTE", "PENDING");
    private static final Map<String, String> SECTION_TITLES = Map.of(
            "TOPIC", "议题", "CONCLUSION", "结论", "DISPUTE", "分歧", "PENDING", "待办");
    private static final Set<String> FIELDS =
            Set.of("OWNER_MEMBER_ID", "DEADLINE", "TASK", "MISSING_ACTION");

    public NormalizedAgentResult normalize(AgentResult result, List<MeetingMember> members,
                                           List<TranscriptSegment> transcript) {
        if (result == null) {
            throw new AgentValidationException("智能整理结果为空");
        }
        Map<String, List<AgentResult.AgentItem>> grouped = new LinkedHashMap<>();
        for (AgentResult.AgentSection section : safe(result.sections())) {
            if (section == null || !SECTION_ORDER.contains(section.type())) {
                continue;
            }
            grouped.computeIfAbsent(section.type(), key -> new ArrayList<>())
                    .addAll(safe(section.items()));
        }

        Set<String> validRefs = new java.util.LinkedHashSet<>();
        for (TranscriptSegment segment : transcript) {
            validRefs.add(segment.getRefCode());
        }

        List<NormalizedAgentResult.Section> sections = new ArrayList<>();
        int sectionSeq = 0;
        for (String type : SECTION_ORDER) {
            List<AgentResult.AgentItem> rawItems = grouped.get(type);
            if (rawItems == null || rawItems.isEmpty()) {
                throw new AgentValidationException("缺少四段纪要类型: " + type);
            }
            List<NormalizedAgentResult.Item> items = new ArrayList<>();
            int itemSeq = 0;
            for (AgentResult.AgentItem raw : rawItems) {
                if (raw == null || raw.content() == null || raw.content().trim().isEmpty()) {
                    throw new AgentValidationException("纪要条目内容为空");
                }
                String content = raw.content().trim();
                if (content.length() > 500) {
                    throw new AgentValidationException("纪要条目超过 500 字");
                }
                List<String> refs = new ArrayList<>();
                for (String ref : safe(raw.refs())) {
                    if (validRefs.contains(ref) && !refs.contains(ref)) {
                        refs.add(ref);
                    }
                }
                if (refs.isEmpty()) {
                    throw new AgentValidationException("纪要条目缺少有效引用");
                }
                BigDecimal confidence = raw.confidence() == null ? BigDecimal.valueOf(0.8) : raw.confidence();
                if (confidence.compareTo(BigDecimal.ZERO) < 0 || confidence.compareTo(BigDecimal.ONE) > 0) {
                    confidence = BigDecimal.valueOf(0.8);
                }
                items.add(new NormalizedAgentResult.Item(content, refs, confidence));
                itemSeq++;
            }
            sectionSeq++;
            sections.add(new NormalizedAgentResult.Section(type, SECTION_TITLES.get(type), sectionSeq, items));
        }

        List<NormalizedAgentResult.Action> actions = new ArrayList<>();
        List<AgentResult.AgentAction> rawActions = safe(result.actions());
        if (rawActions.size() > 50) {
            throw new AgentValidationException("行动项超过 50 条");
        }
        for (AgentResult.AgentAction raw : rawActions) {
            if (raw == null || raw.task() == null || raw.task().trim().isEmpty()) {
                throw new AgentValidationException("行动项任务为空");
            }
            String task = raw.task().trim();
            if (task.length() > 500) {
                throw new AgentValidationException("行动项任务超过 500 字");
            }
            String rawOwnerName = raw.ownerName() == null ? null : raw.ownerName().trim();
            if (rawOwnerName != null && rawOwnerName.isEmpty()) {
                rawOwnerName = null;
            }
            MeetingMember owner = findMember(members, rawOwnerName);
            String sourceRef = validRefs.contains(raw.sourceRef()) ? raw.sourceRef() : null;
            actions.add(new NormalizedAgentResult.Action(task,
                    owner == null ? null : owner.getId(),
                    owner == null ? rawOwnerName : owner.getName(),
                    owner == null ? null : owner.getUserId(),
                    raw.deadline(), sourceRef));
        }

        List<NormalizedAgentResult.Question> questions = new ArrayList<>();
        Set<String> asked = new HashSet<>();
        for (AgentResult.AgentQuestion raw : safe(result.questions())) {
            if (raw == null || !FIELDS.contains(raw.field())) {
                continue;
            }
            boolean meetingLevel = "MISSING_ACTION".equals(raw.field());
            int actionIndex = raw.actionIndex() == null ? -1 : raw.actionIndex();
            if (!meetingLevel && (actionIndex < 0 || actionIndex >= actions.size())) {
                continue;
            }
            if (meetingLevel && (raw.prompt() == null || raw.prompt().isBlank())) {
                continue;
            }
            NormalizedAgentResult.Action action = meetingLevel ? null : actions.get(actionIndex);
            String questionKey = meetingLevel
                    ? "MISSING_ACTION:" + raw.prompt().trim()
                    : actionIndex + ":" + raw.field();
            if (asked.contains(questionKey)) {
                continue;
            }
            if (action != null && "OWNER_MEMBER_ID".equals(raw.field())
                    && action.ownerName() != null && !action.ownerName().isBlank()) {
                continue;
            }
            if (action != null && "DEADLINE".equals(raw.field()) && action.deadline() != null) {
                continue;
            }
            if (action != null && "TASK".equals(raw.field())
                    && action.task() != null && !action.task().isBlank()) {
                continue;
            }
            if (meetingLevel) {
                if (questions.size() < 100) {
                    questions.add(new NormalizedAgentResult.Question(-1, raw.field(),
                            raw.prompt().trim(), List.of()));
                    asked.add(questionKey);
                }
                continue;
            }
            List<AgentResult.AgentOption> options = new ArrayList<>();
            for (AgentResult.AgentOption option : safe(raw.options())) {
                if (option == null || option.value() == null) {
                    continue;
                }
                if ("OWNER_MEMBER_ID".equals(raw.field())) {
                    MeetingMember member = findMember(members, option.value());
                    if (member == null) {
                        try {
                            member = members.stream().filter(m -> m.getId().toString().equals(option.value()))
                                    .findFirst().orElse(null);
                        } catch (NumberFormatException ignored) {
                            member = null;
                        }
                    }
                    if (member != null) {
                        options.add(new AgentResult.AgentOption(String.valueOf(member.getId()), member.getName()));
                    }
                } else if ("DEADLINE".equals(raw.field())) {
                    try {
                        LocalDate date = LocalDate.parse(option.value());
                        options.add(new AgentResult.AgentOption(date.toString(), date.toString()));
                    } catch (Exception ignored) {
                        // skip invalid date option
                    }
                } else {
                    options.add(new AgentResult.AgentOption(option.value(), option.label()));
                }
            }
            boolean answerNeedsFreeText = "OWNER_MEMBER_ID".equals(raw.field())
                    || "DEADLINE".equals(raw.field());
            if ((!options.isEmpty() || answerNeedsFreeText) && questions.size() < 100) {
                String prompt = raw.prompt() == null || raw.prompt().isBlank()
                        ? defaultPrompt(raw.field(), action.task()) : raw.prompt();
                questions.add(new NormalizedAgentResult.Question(actionIndex, raw.field(), prompt, options));
                asked.add(questionKey);
            }
        }
        for (int i = 0; i < actions.size(); i++) {
            NormalizedAgentResult.Action action = actions.get(i);
            if ((action.ownerName() == null || action.ownerName().isBlank())
                    && !asked.contains(i + ":OWNER_MEMBER_ID") && questions.size() < 100) {
                List<AgentResult.AgentOption> options = new ArrayList<>();
                for (MeetingMember member : members) {
                    options.add(new AgentResult.AgentOption(String.valueOf(member.getId()), member.getName()));
                }
                questions.add(new NormalizedAgentResult.Question(i, "OWNER_MEMBER_ID",
                        defaultPrompt("OWNER_MEMBER_ID", action.task()), options));
                asked.add(i + ":OWNER_MEMBER_ID");
            }
            if (action.deadline() == null
                    && !asked.contains(i + ":DEADLINE") && questions.size() < 100) {
                questions.add(new NormalizedAgentResult.Question(i, "DEADLINE",
                        defaultPrompt("DEADLINE", action.task()), List.of()));
                asked.add(i + ":DEADLINE");
            }
        }
        boolean hasMissingActionQuestion = questions.stream()
                .anyMatch(q -> "MISSING_ACTION".equals(q.field()));
        if (!hasMissingActionQuestion) {
            for (NormalizedAgentResult.Section section : sections) {
                if (!"CONCLUSION".equals(section.type())) {
                    continue;
                }
                for (NormalizedAgentResult.Item item : section.items()) {
                    boolean covered = actions.stream().anyMatch(action -> action.sourceRef() != null
                            && item.refs().contains(action.sourceRef()));
                    if (!covered && questions.size() < 100) {
                        String prompt = "结论「" + item.content()
                                + "」没有对应行动项。请补充行动项，或确认确实没有行动项。";
                        questions.add(new NormalizedAgentResult.Question(-1, "MISSING_ACTION",
                                prompt, List.of()));
                    }
                }
            }
        }
        return new NormalizedAgentResult(sections, actions, questions);
    }

    private MeetingMember findMember(List<MeetingMember> members, String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return members.stream()
                .filter(m -> name.equals(m.getName()) || name.equals(m.getAlias()))
                .findFirst().orElse(null);
    }

    private String defaultPrompt(String field, String task) {
        return switch (field) {
            case "OWNER_MEMBER_ID" -> "「" + task + "」由谁负责？";
            case "DEADLINE" -> "「" + task + "」的截止时间？";
            case "MISSING_ACTION" -> "这条结论没有对应行动项，是否确实不需要后续动作？";
            default -> "请补充「" + task + "」的信息";
        };
    }

    private <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values;
    }
}
