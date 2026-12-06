package com.shengdong.meetingaction.meeting;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class MeetingDtos {
    private MeetingDtos() {
    }

    public record MemberRequest(
            @NotBlank @Size(max = 40) String name,
            @Size(max = 40) String alias) {
    }

    public record MeetingCreateRequest(
            @NotBlank @Size(max = 120) String title,
            @NotNull LocalDate meetingDate,
            @NotNull @Min(1) @Max(1440) Integer durationMin,
            @NotBlank @Size(min = 20, max = 20000) String rawText,
            @Valid @Size(max = 50) List<@NotNull MemberRequest> members) {
    }

    public record MeetingCreateResponse(Long id, String status) {
    }

    public record MemberView(Long id, String name, String alias, Long userId) {
    }

    public record MeetingListItem(Long id, String title, LocalDate meetingDate, Integer durationMin,
                                  String status, long actionCount, long pendingCount,
                                  LocalDateTime createdAt) {
    }

    public record MeetingDetail(Long id, String title, LocalDate meetingDate, Integer durationMin,
                                String status, String rawText, List<MemberView> members,
                                LocalDateTime createdAt, LocalDateTime updatedAt) {
    }
}
