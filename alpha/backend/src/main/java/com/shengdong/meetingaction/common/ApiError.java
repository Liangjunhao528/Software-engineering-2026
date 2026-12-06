package com.shengdong.meetingaction.common;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String code, String message, String traceId, List<ErrorDetail> details) {
}
