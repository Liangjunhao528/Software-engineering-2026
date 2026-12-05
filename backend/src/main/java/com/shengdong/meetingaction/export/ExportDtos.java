package com.shengdong.meetingaction.export;

import jakarta.validation.constraints.NotNull;

public final class ExportDtos {
    private ExportDtos() {
    }

    public record ExportRequest(@NotNull String format) {
    }

    public record ExportResponse(String fileName, String contentType, String content) {
    }
}
