package com.shengdong.meetingaction.agent;

public interface AgentClient {
    AgentResult call(AgentRequest request) throws Exception;
}
