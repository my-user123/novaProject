package com.yang.code.domain.dto;

import lombok.Data;
import jakarta.validation.constraints.NotNull;

/**
 * 查询他人主页
 */
@Data
public class UserProfileDTO {
    @NotNull(message = "目标用户ID不能为null")
    private Long targetUserId;

    // 分页查询 按照发布时间倒叙处理
    // 页码
    private Integer pageNum;

    // 每页的战术数量
    private Integer pageSize = 10;

}
