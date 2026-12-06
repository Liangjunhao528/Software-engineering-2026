package com.shengdong.meetingaction.question;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class QuestionDtos {
    private QuestionDtos() {
    }

    public record Option(String value, String label) {
    }

    public record QuestionView(Long id, Long actionItemId, String field, String prompt, List<Option> options,
                               String status, String answer, LocalDateTime createdAt, LocalDateTime answeredAt) {
    }

    public record QuestionListResponse(Long meetingId, List<QuestionView> items) {
    }

    public record AppliedTo(Long actionItemId, Long ownerMemberId, LocalDate deadline) {
    }

    public record AnswerResponse(Long id, String status, AppliedTo appliedTo, LocalDateTime answeredAt,
                                 String meetingStatus, long remainingQuestions) {
    }

    public record SkipResponse(Long id, String status, LocalDateTime skippedAt) {
    }

    public static class AnswerRequest {
        private String answer;
        private String optionValue;

        public String getAnswer() {
            return answer;
        }

        public void setAnswer(String answer) {
            this.answer = answer;
        }

        public String getOptionValue() {
            return optionValue;
        }

        public void setOptionValue(String optionValue) {
            this.optionValue = optionValue;
        }
    }
}
