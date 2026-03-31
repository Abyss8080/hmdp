package com.hmdp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("tb_feedback")
public class Feedback {
    /**
     * 主键 自增
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户id NOT NULL
     */
    private Long userId;

    /**
     * 评价对象 0:系统反馈 1:商户反馈 NOT NULL
     */
    private Integer type;

    /**
     * 商户id 允许NULL
     */
    private Long shopId;

    /**
     * 评价内容 NOT NULL
     */
    private String content;
}
