package com.shengdong.meetingaction.agent;

public final class AgentDtos {
    private AgentDtos() {
    }

    public record ProcessResponse(Long meetingId, Long runId, String status) {
    }

    public record ProgressResponse(Long meetingId, Long runId, String status, String stage,
                                   long elapsedMs, boolean ready, boolean clarifying, boolean failed,
                                   String errorCode) {
    }
}
