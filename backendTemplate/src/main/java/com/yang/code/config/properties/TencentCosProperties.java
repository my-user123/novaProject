package com.yang.code.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 腾讯云 COS 配置属性。
 */
@Data
@ConfigurationProperties(prefix = "tencent.cos")
public class TencentCosProperties {

    /**
     * 是否启用 COS 存储。
     */
    private boolean enabled = true;

    /**
     * 密钥 ID。
     */
    private String secretId;

    /**
     * 密钥 Key。
     */
    private String secretKey;

    /**
     * 存储桶地域（例如 ap-nanjing）。
     */
    private String region;

    /**
     * 存储桶名称。
     */
    private String bucketName;

    /**
     * 对外访问域名（例如 https://xxx.cos.ap-nanjing.myqcloud.com）。
     */
    private String domain;

    /**
     * 用户头像目录。
     */
    private String avatarDir = "user-avatar";

    /**
     * 文章封面目录。
     */
    private String articleCoverDir = "article-cover";

    /**
     * 专栏封面目录。
     */
    private String workspaceCoverDir = "workspace-cover";
}

