package com.yang.code.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConversationOpenVO {

    /**
     * 单聊会话ID（存在则返回旧ID，不存在则返回新建ID）。
     */
    private Long conversationId;
}
