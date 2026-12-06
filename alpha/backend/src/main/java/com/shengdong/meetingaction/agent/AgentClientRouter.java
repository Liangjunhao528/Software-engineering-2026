package com.shengdong.meetingaction.agent;

import com.shengdong.meetingaction.config.AgentProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AgentClientRouter {
    private static final Logger log = LoggerFactory.getLogger(AgentClientRouter.class);

    private final AgentProperties properties;
    private final MockAgentClient mockAgentClient;
    private final RuleAgentClient ruleAgentClient;
    private final HttpAgentClient httpAgentClient;

    public AgentClientRouter(AgentProperties properties, MockAgentClient mockAgentClient,
                             RuleAgentClient ruleAgentClient, HttpAgentClient httpAgentClient) {
        this.properties = properties;
        this.mockAgentClient = mockAgentClient;
        this.ruleAgentClient = ruleAgentClient;
        this.httpAgentClient = httpAgentClient;
    }

    public AgentResult call(AgentRequest request) {
        String mode = properties.getMode() == null ? "mock" : properties.getMode().trim().toLowerCase();
        if ("llm".equals(mode)) {
            try {
                return httpAgentClient.call(request);
            } catch (Exception ex) {
                log.warn("LLM agent failed, fallback to rule: {}", ex.getMessage());
                return ruleAgentClient.call(request);
            }
        }
        if ("rule".equals(mode)) {
            return ruleAgentClient.call(request);
        }
        return mockAgentClient.call(request);
    }
}
