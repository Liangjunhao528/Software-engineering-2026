package com.shengdong.meetingaction.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("meeting")
public class Meeting {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private LocalDate meetingTime;
    private Integer durationMin;
    private String status;
    private Long createdBy;
    private String rawText;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
