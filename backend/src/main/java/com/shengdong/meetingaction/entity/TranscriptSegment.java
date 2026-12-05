package com.shengdong.meetingaction.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("transcript_segment")
public class TranscriptSegment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long meetingId;
    private String refCode;
    private String speaker;
    private String content;
    private Integer startMs;
    private Integer seq;
}
