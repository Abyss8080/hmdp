package com.hmdp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("tb_user_info")
public class UserInfo {
    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;
    private String city;
    private String introduce;
    private String fans;
    private String followee;
    private Integer gender;
    private LocalDateTime birthday;
    private Integer credits;
    private Integer level;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
