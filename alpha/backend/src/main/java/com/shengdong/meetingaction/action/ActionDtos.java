package com.shengdong.meetingaction.action;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonSetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ActionDtos {
    private ActionDtos() {
    }

    public record ActionView(Long id, Long meetingId, String task, Long ownerMemberId, String ownerName,
                             Long ownerUserId, LocalDate deadline, String status, String sourceRef,
                             boolean confirmable, List<String> blockReasons,
                             LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime confirmedAt) {
    }

    public record ActionStats(long total, long pending, long confirmed, long inProgress, long done,
                              long cancelled, BigDecimal completionRate) {
    }

    public record ActionListResponse(Long meetingId, List<ActionView> items, ActionStats stats) {
    }

    public static class ActionPatchRequest {
        @NotNull
        @Schema(allowableValues = {"UPDATE", "CONFIRM", "CANCEL", "START", "DONE"})
        private String action;
        @Size(min = 1, max = 500)
        private String task;
        private Long ownerMemberId;
        @Size(max = 40)
        private String ownerName;
        private LocalDate deadline;
        private boolean ownerMemberIdPresent;
        private boolean ownerNamePresent;
        private boolean deadlinePresent;

        public String getAction() {
            return action;
        }

        public void setAction(String action) {
            this.action = action;
        }

        public String getTask() {
            return task;
        }

        public void setTask(String task) {
            this.task = task;
        }

        public Long getOwnerMemberId() {
            return ownerMemberId;
        }

        @JsonSetter("ownerMemberId")
        public void setOwnerMemberId(Long ownerMemberId) {
            this.ownerMemberId = ownerMemberId;
            this.ownerMemberIdPresent = true;
        }

        public String getOwnerName() {
            return ownerName;
        }

        @JsonSetter("ownerName")
        public void setOwnerName(String ownerName) {
            this.ownerName = ownerName;
            this.ownerNamePresent = true;
        }

        public LocalDate getDeadline() {
            return deadline;
        }

        @JsonSetter("deadline")
        public void setDeadline(LocalDate deadline) {
            this.deadline = deadline;
            this.deadlinePresent = true;
        }

        @Schema(hidden = true)
        public boolean isOwnerMemberIdPresent() {
            return ownerMemberIdPresent;
        }

        @Schema(hidden = true)
        public boolean isOwnerNamePresent() {
            return ownerNamePresent;
        }

        @Schema(hidden = true)
        public boolean isDeadlinePresent() {
            return deadlinePresent;
        }
    }

    public record BatchConfirmRequest(@NotEmpty @Size(max = 100) List<@NotNull Long> ids) {
    }

    public record BatchResult(Long id, boolean success, String code, String message) {
    }

    public record BatchConfirmResponse(List<BatchResult> results, int successCount, int failedCount) {
    }
}
