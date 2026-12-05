package com.shengdong.meetingaction.mapper;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengdong.meetingaction.entity.ActionItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ActionItemMapper extends BaseMapper<ActionItem> {

    @Update("UPDATE action_item SET status = 'CONFIRMED', confirmed_at = #{now}, updated_at = #{now} "
            + "WHERE id = #{id} AND status = 'PENDING'")
    int confirmIfPending(@Param("id") Long id, @Param("now") LocalDateTime now);
}
