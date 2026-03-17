package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 创建群聊请求参数。
 */
@Data
public class CreateGroupConversationDTO {

    /**
     * 群聊名称。
     * 不能为空，最长64个字符。
     */
    @NotBlank(message = "群聊名称不能为空")
    @Size(max = 64, message = "群聊名称最长64个字符")
    private String title;

    /**
     * 初始成员ID列表（不含群主自己，后端会自动把群主加进去）。
     * 至少选1人，最多支持499人（加上群主共500人）。
     */
    @NotEmpty(message = "至少选择一名群成员")
    @Size(min = 1, max = 499, message = "群成员数量应在1到499人之间")
    private List<Long> memberIds;
}
