package com.shengdong.meetingaction.agent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.shengdong.meetingaction.config.AgentProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class HttpAgentClient implements AgentClient {
    private static final String CLARIFICATION_POLICY = """
            先完成会议纪要（议题/结论/争议/待办）和行动项，再逐条自查信息是否足以执行：
            1. 每条结论都必须有对应行动项；没有则生成 MISSING_ACTION 追问，询问“是否确实没有行动项”；若有，要求补充任务内容。
            2. 每条行动项必须有负责人和截止时间；缺失时分别生成 OWNER_MEMBER_ID、DEADLINE 追问。
            3. 即使会议没有选择参会成员，也必须生成 OWNER_MEMBER_ID 追问，允许用户自由输入姓名；不得因为没有候选人而跳过。
            4. 争议和待确认段落若没有明确后续动作，也要生成追问，询问由谁在何时推进或如何确认。
            5. 追问要具体、可回答、带上下文，必要时给出 options；不要泛泛而问。
            """;
    private final AgentProperties properties;
    private final AgentPayloadParser parser;

    public HttpAgentClient(AgentProperties properties, AgentPayloadParser parser) {
        this.properties = properties;
        this.parser = parser;
    }

    @Override
    public AgentResult call(AgentRequest request) {
        if (properties.getBaseUrl() == null || properties.getBaseUrl().isBlank()) {
            throw new AgentValidationException("AGENT_BASE_URL 未配置");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(properties.getTimeoutSeconds() * 1000);
        RestClient client = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(factory)
                .build();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", request.title());
        body.put("meetingDate", request.meetingDate() == null ? "" : request.meetingDate().toString());
        body.put("rawText", request.rawText());
        body.put("members", request.memberNames() == null ? List.of() : request.memberNames());
        body.put("transcript", request.transcript().stream()
                .map(s -> Map.of("refCode", s.getRefCode(), "speaker", s.getSpeaker(),
                        "content", s.getContent(), "startMs", s.getStartMs()))
                .toList());
        body.put("clarificationPolicy", CLARIFICATION_POLICY);
        JsonNode root = client.post()
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        if (root == null) {
            throw new AgentValidationException("智能整理返回为空");
        }
        return parser.parse(root, request);
    }
}
