package com.shengdong.meetingaction.agent;

public class AgentValidationException extends RuntimeException {
    public AgentValidationException(String message) {
        super(message);
    }

    public AgentValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
