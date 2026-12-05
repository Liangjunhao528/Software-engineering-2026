package com.shengdong.meetingaction.minutes;

import java.math.BigDecimal;
import java.util.List;

public final class MinutesDtos {
    private MinutesDtos() {
    }

    public record Item(Long id, int seq, String content, List<String> refs, BigDecimal confidence) {
    }

    public record Section(String type, String title, int seq, List<Item> items) {
    }

    public record MinutesResponse(Long meetingId, String status, List<Section> sections) {
    }

    public record TranscriptItem(String refCode, String speaker, String content, int startMs) {
    }

    public record TranscriptResponse(Long meetingId, List<TranscriptItem> items) {
    }
}
