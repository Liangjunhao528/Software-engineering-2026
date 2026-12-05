package com.shengdong.meetingaction.agent;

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
        Map<String, Object> body = Map.of(
                "title", request.title(),
                "meetingDate", request.meetingDate() == null ? "" : request.meetingDate().toString(),
                "rawText", request.rawText(),
                "members", request.memberNames() == null ? List.of() : request.memberNames(),
                "transcript", request.transcript().stream()
                        .map(s -> Map.of("refCode", s.getRefCode(), "speaker", s.getSpeaker(),
                                "content", s.getContent(), "startMs", s.getStartMs()))
                        .toList());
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
