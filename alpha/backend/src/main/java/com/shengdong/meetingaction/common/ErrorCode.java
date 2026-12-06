package com.shengdong.meetingaction.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    AUTH_001(HttpStatus.UNAUTHORIZED, "用户名或密码错误"),
    AUTH_002(HttpStatus.UNAUTHORIZED, "未登录或登录已过期"),
    AUTH_003(HttpStatus.FORBIDDEN, "账号已被禁用"),
    AUTH_004(HttpStatus.FORBIDDEN, "没有访问权限"),
    MEETING_001(HttpStatus.BAD_REQUEST, "会议标题、日期或正文不合法"),
    MEETING_002(HttpStatus.BAD_REQUEST, "会议成员信息不合法"),
    MEETING_003(HttpStatus.CONFLICT, "会议尚未整理完成"),
    MEETING_004(HttpStatus.NOT_FOUND, "会议不存在"),
    MEETING_005(HttpStatus.CONFLICT, "会议正在处理或已整理完成"),
    MEETING_006(HttpStatus.CONFLICT, "会议信息尚未补全，请先回答追问"),
    ACTION_001(HttpStatus.CONFLICT, "行动项缺少负责人，无法确认"),
    ACTION_002(HttpStatus.BAD_REQUEST, "截止时间不合法"),
    ACTION_003(HttpStatus.CONFLICT, "行动项状态已变化，请刷新后重试"),
    ACTION_004(HttpStatus.BAD_REQUEST, "行动项状态流转不合法"),
    ACTION_005(HttpStatus.NOT_FOUND, "行动项不存在"),
    QUESTION_001(HttpStatus.CONFLICT, "追问已关闭"),
    QUESTION_002(HttpStatus.NOT_FOUND, "追问不存在"),
    AGENT_001(HttpStatus.BAD_GATEWAY, "智能整理服务暂不可用"),
    AGENT_002(HttpStatus.UNPROCESSABLE_ENTITY, "智能整理结果格式不合法"),
    EXPORT_001(HttpStatus.BAD_REQUEST, "不支持的导出格式"),
    COMMON_400(HttpStatus.BAD_REQUEST, "请求参数不合法"),
    COMMON_404(HttpStatus.NOT_FOUND, "资源不存在"),
    COMMON_409(HttpStatus.CONFLICT, "请求冲突"),
    COMMON_500(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
