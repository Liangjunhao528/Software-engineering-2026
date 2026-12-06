package com.shengdong.meetingaction.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("minutes_section")
public class MinutesSection {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long meetingId;
    private String type;
    private String title;
    private Integer seq;
}
