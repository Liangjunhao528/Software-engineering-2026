package com.shengdong.meetingaction.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("clarify_question")
public class ClarifyQuestion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long meetingId;
    private Long actionItemId;
    private String field;
    private String prompt;
    private String optionsJson;
    private String status;
    private String answer;
    private String appliedTo;
    private LocalDateTime createdAt;
    private LocalDateTime answeredAt;
}
