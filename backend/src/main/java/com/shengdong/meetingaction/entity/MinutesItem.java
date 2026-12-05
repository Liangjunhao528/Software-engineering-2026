package com.shengdong.meetingaction.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("minutes_item")
public class MinutesItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sectionId;
    private Integer seq;
    private String content;
    private String refsJson;
    private BigDecimal confidence;
}
