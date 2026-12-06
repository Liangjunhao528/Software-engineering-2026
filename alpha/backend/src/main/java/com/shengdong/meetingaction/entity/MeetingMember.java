package com.shengdong.meetingaction.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("meeting_member")
public class MeetingMember {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long meetingId;
    private String name;
    private String alias;
    private Long userId;
}
