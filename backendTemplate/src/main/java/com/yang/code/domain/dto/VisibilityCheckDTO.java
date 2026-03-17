package com.yang.code.domain.dto;

import lombok.Data;

@Data
public class VisibilityCheckDTO {
    /** 专栏ID（如果是独立文章，传 null） */
    private Long workSpaceId;

    /** 用户期望设置的文章可见性 */
    private Integer articleVisibility;
}