package com.yang.code.domain.enums;

import lombok.Getter;

/**
 * 上传业务类型。
 * <p>
 * 通过业务类型把文件归档到不同目录，便于后续做权限和生命周期管理。
 * </p>
 */
@Getter
public enum UploadBizType {

    /**
     * 用户头像。
     */
    AVATAR("avatar"),

    /**
     * 文章封面图。
     */
    ARTICLE_COVER("article_cover"),

    /**
     * 专栏封面图。
     */
    WORKSPACE_COVER("workspace_cover");

    private final String code;

    UploadBizType(String code) {
        this.code = code;
    }

    /**
     * 根据前端传入 code 解析枚举。
     */
    public static UploadBizType fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (UploadBizType value : values()) {
            if (value.code.equalsIgnoreCase(code)) {
                return value;
            }
        }
        return null;
    }
}

