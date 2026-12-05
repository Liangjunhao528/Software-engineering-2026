package com.shengdong.meetingaction.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("action_item")
public class ActionItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long meetingId;
    private String task;
    private Long ownerMemberId;
    private String ownerName;
    private Long ownerUserId;
    private LocalDate deadline;
    private String status;
    private String sourceRef;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime confirmedAt;
}
