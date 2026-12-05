package com.shengdong.meetingaction.common;

import java.util.List;

public record ApiError(String code, String message, String traceId, List<ErrorDetail> details) {
}
