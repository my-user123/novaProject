package com.yang.code.config;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.region.Region;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.config.properties.TencentCosProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * 腾讯云 COS 客户端配置。
 */
@Configuration
@EnableConfigurationProperties(TencentCosProperties.class)
public class TencentCosConfig {

    /**
     * 创建 COSClient，并在容器销毁时自动关闭连接池。
     */
    @Bean(destroyMethod = "shutdown")
    @ConditionalOnProperty(prefix = "tencent.cos", name = "enabled", havingValue = "true", matchIfMissing = true)
    public COSClient cosClient(TencentCosProperties properties) {
        if (!StringUtils.hasText(properties.getSecretId())
                || !StringUtils.hasText(properties.getSecretKey())
                || !StringUtils.hasText(properties.getRegion())) {
            throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "腾讯云 COS 配置不完整，请检查 secret-id/secret-key/region");
        }

        COSCredentials credentials = new BasicCOSCredentials(properties.getSecretId(), properties.getSecretKey());
        ClientConfig clientConfig = new ClientConfig(new Region(properties.getRegion()));
        return new COSClient(credentials, clientConfig);
    }
}

