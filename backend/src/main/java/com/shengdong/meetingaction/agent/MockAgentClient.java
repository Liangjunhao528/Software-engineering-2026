package com.shengdong.meetingaction.agent;

import java.io.InputStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class MockAgentClient implements AgentClient {
    private final ObjectMapper mapper = new ObjectMapper();
    private final AgentPayloadParser parser;

    public MockAgentClient(AgentPayloadParser parser) {
        this.parser = parser;
    }

    @Override
    public AgentResult call(AgentRequest request) {
        try (InputStream in = new ClassPathResource("agent-output.json").getInputStream()) {
            JsonNode root = mapper.readTree(in);
            return parser.parse(root, request);
        } catch (Exception ex) {
            throw new AgentValidationException("mock 夹具读取失败", ex);
        }
    }
}
