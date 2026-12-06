package com.shengdong.meetingaction.agent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.shengdong.meetingaction.entity.TranscriptSegment;
import org.springframework.stereotype.Component;

@Component
public class RuleAgentClient implements AgentClient {

    @Override
    public AgentResult call(AgentRequest request) {
        List<TranscriptSegment> transcript = request.transcript();
        List<String> refs = transcript.stream().map(TranscriptSegment::getRefCode).toList();
        List<String> memberNames = request.memberNames() == null ? List.of() : request.memberNames();
        LocalDate baseDate = request.meetingDate() == null ? LocalDate.now() : request.meetingDate();

        List<AgentResult.AgentSection> sections = new ArrayList<>();
        sections.add(section("TOPIC", "议题", 1, pick(transcript, 0, 3, "会议围绕当前迭代目标展开讨论。"), refs));
        sections.add(section("CONCLUSION", "结论", 2, pick(transcript, 3, 3, "会议形成了阶段性结论。"), refs));
        sections.add(section("DISPUTE", "分歧", 3, pick(transcript, 6, 1, "部分事项会上未达成一致。"), refs));
        sections.add(section("PENDING", "待办", 4, pick(transcript, 7, 1, "待办事项需要会后继续推进。"), refs));

        String first = memberNames.isEmpty() ? null : memberNames.get(0);
        String second = memberNames.size() > 1 ? memberNames.get(1) : null;
        List<AgentResult.AgentAction> actions = List.of(
                new AgentResult.AgentAction("冻结 OpenAPI 契约并补齐示例", first, baseDate.plusDays(4),
                        ref(refs, 3)),
                new AgentResult.AgentAction("补齐数据库索引设计", null, baseDate.plusDays(1), ref(refs, 1)),
                new AgentResult.AgentAction("完成行动项批量确认与追问抽屉", second, baseDate.plusDays(5),
                        ref(refs, 4)),
                new AgentResult.AgentAction("出答辩 PPT 初稿", null, null, ref(refs, 7)));

        List<AgentResult.AgentOption> ownerOptions = new ArrayList<>();
        for (String name : memberNames) {
            ownerOptions.add(new AgentResult.AgentOption(name, name));
        }
        List<AgentResult.AgentQuestion> questions = new ArrayList<>();
        for (int i = 0; i < actions.size(); i++) {
            AgentResult.AgentAction action = actions.get(i);
            if (action.ownerName() == null || action.ownerName().isBlank()) {
                questions.add(new AgentResult.AgentQuestion(i, "OWNER_MEMBER_ID",
                        "「" + action.task() + "」由谁负责？", ownerOptions));
            }
            if (action.deadline() == null) {
                LocalDate suggested = baseDate.plusDays(10);
                questions.add(new AgentResult.AgentQuestion(i, "DEADLINE",
                        "「" + action.task() + "」的截止时间？",
                        List.of(new AgentResult.AgentOption(suggested.toString(), suggested.toString()),
                                new AgentResult.AgentOption(suggested.plusDays(1).toString(),
                                        suggested.plusDays(1).toString()),
                                new AgentResult.AgentOption(suggested.plusDays(2).toString(),
                                        suggested.plusDays(2).toString()))));
            }
        }

        return new AgentResult(sections, actions, questions);
    }

    private AgentResult.AgentSection section(String type, String title, int seq, List<AgentResult.AgentItem> items,
                                              List<String> refs) {
        return new AgentResult.AgentSection(type, title, seq, items);
    }

    private List<AgentResult.AgentItem> pick(List<TranscriptSegment> transcript, int start, int count,
                                              String fallback) {
        List<AgentResult.AgentItem> items = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int index = (start + i) % Math.max(1, transcript.size());
            String content = transcript.isEmpty() ? fallback : transcript.get(index).getContent();
            if (content == null || content.isBlank()) {
                content = fallback;
            }
            if (content.length() > 500) {
                content = content.substring(0, 500);
            }
            String ref = transcript.isEmpty() ? null : transcript.get(index).getRefCode();
            items.add(new AgentResult.AgentItem(content, ref == null ? List.of() : List.of(ref),
                    BigDecimal.valueOf(0.8)));
        }
        return items;
    }

    private String ref(List<String> refs, int index) {
        return refs.isEmpty() ? null : refs.get(Math.min(index, refs.size() - 1));
    }
}
