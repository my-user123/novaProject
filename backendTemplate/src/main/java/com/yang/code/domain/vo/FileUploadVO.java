package com.yang.code.domain.vo;

import lombok.Builder;
import lombok.Data;

/**
 * 文件上传返回体。
 */
@Data
@Builder
public class FileUploadVO {

    /**
     * 文件访问 URL。
     */
    private String url;

    /**
     * COS 对象 Key。
     */
    private String key;

    /**
     * 上传业务类型（avatar/article_cover/workspace_cover）。
     */
    private String bizType;

    /**
     * 原始文件名。
     */
    private String originalFilename;

    /**
     * 文件大小（字节）。
     */
    private Long size;
}

