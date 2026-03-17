package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OpenSingleConversationDTO {

    /**
     * 目标用户ID（准备私信的人）。
     */
    @NotNull(message = "目标用户ID不能为空")
    private Long targetUserId;
}
