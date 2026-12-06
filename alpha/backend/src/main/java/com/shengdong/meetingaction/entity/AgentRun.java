package com.shengdong.meetingaction.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("agent_run")
public class AgentRun {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long meetingId;
    private String status;
    private String stage;
    private String model;
    private Integer inputTokens;
    private Integer outputTokens;
    private String errorCode;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Long latencyMs;
}
