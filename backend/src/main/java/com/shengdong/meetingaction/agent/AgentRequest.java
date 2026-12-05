package com.shengdong.meetingaction.agent;

import java.time.LocalDate;
import java.util.List;

import com.shengdong.meetingaction.entity.TranscriptSegment;

public record AgentRequest(String title, String rawText, LocalDate meetingDate,
                           List<String> memberNames, List<TranscriptSegment> transcript) {
}
