package com.yang.code.service.impl;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.CannedAccessControlList;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.model.PutObjectRequest;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.config.properties.TencentCosProperties;
import com.yang.code.domain.enums.UploadBizType;
import com.yang.code.domain.vo.FileUploadVO;
import com.yang.code.service.ObjectStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * 腾讯云 COS 对象存储实现。
 * <p>
 * 主流程：参数校验 -> 生成对象 key -> 上传 COS -> 返回 URL。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tencent.cos", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class TencentCosStorageServiceImpl implements ObjectStorageService {

    private static final DateTimeFormatter DATE_PATH_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    /**
     * 腾讯云 COS SDK 客户端。
     */
    private final COSClient cosClient;
    /**
     * 腾讯云 COS 相关配置（bucket/domain/目录等）。
     */
    private final TencentCosProperties properties;

    @Override
    public FileUploadVO upload(MultipartFile file, UploadBizType bizType, Long currentUserId) {
        // 1) 基础参数校验。
        if (file == null || file.isEmpty())
            throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "上传文件不能为空");
        if (bizType == null) throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "上传业务类型不能为空");
        if (currentUserId == null) throw new CustomException(ResultCode.UNAUTHORIZED);
        if (!StringUtils.hasText(properties.getBucketName()) || !StringUtils.hasText(properties.getDomain())) {
            throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "COS bucket/domain 配置缺失");
        }

        // 2) 上传类型约束：头像/封面等场景只允许图片 MIME。
        String contentType = file.getContentType();
        if (!StringUtils.hasText(contentType) || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "仅支持图片文件上传");
        }

        // 3) 生成对象后缀与对象 key（key 是 COS 中对象的唯一路径）。
        String extension = resolveExtension(file.getOriginalFilename(), contentType);
        String objectKey = buildObjectKey(bizType, currentUserId, extension);

        try (InputStream inputStream = file.getInputStream()) {
            // 4) 设置对象元数据，便于后续内容分发与下载。
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());
            metadata.setContentType(contentType);

            PutObjectRequest putObjectRequest = new PutObjectRequest(
                    properties.getBucketName(),
                    objectKey,
                    inputStream,
                    metadata
            );
            // 将对象 ACL 设置为公共读，确保前端拿到的 URL 可直接访问预览。
            // 说明：若桶策略显式拒绝匿名读取，仍需在 COS 控制台补充读取策略。
            putObjectRequest.setCannedAcl(CannedAccessControlList.PublicRead);
            // 5) 上传对象到 COS。
            cosClient.putObject(putObjectRequest);

            // 6) 返回访问地址与对象 key。
            String url = buildAccessUrl(objectKey);
            return FileUploadVO.builder()
                    .url(url)
                    .key(objectKey)
                    .bizType(bizType.getCode())
                    .originalFilename(file.getOriginalFilename())
                    .size(file.getSize())
                    .build();
        } catch (Exception e) {
            // 统一兜底异常，避免把底层 SDK 异常细节直接暴露给前端。
            log.error("上传文件到腾讯 COS 失败: bizType={}, userId={}, file={}",
                    bizType.getCode(), currentUserId, file.getOriginalFilename(), e);
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR.getCode(), "上传文件失败，请稍后重试");
        }
    }

    /**
     * 按业务类型拼接目录，保证不同场景文件分桶管理。
     */
    private String buildObjectKey(UploadBizType bizType, Long currentUserId, String extension) {
        // 按业务类型分目录：头像、文章封面、专栏封面互不混放。
        String baseDir = switch (bizType) {
            case AVATAR -> properties.getAvatarDir();
            case ARTICLE_COVER -> properties.getArticleCoverDir();
            case WORKSPACE_COVER -> properties.getWorkspaceCoverDir();
        };
        // 日期分层避免单目录对象过多；文件名带 userId 方便排查。
        String datePath = DATE_PATH_FORMATTER.format(LocalDateTime.now());
        String uuid = UUID.randomUUID().toString().replace("-", "");
        return String.format("%s/%s/%d_%s%s", baseDir, datePath, currentUserId, uuid, extension);
    }

    /**
     * 生成最终访问 URL。
     */
    private String buildAccessUrl(String objectKey) {
        String domain = properties.getDomain();
        // 规范化域名，避免拼接后出现双斜杠。
        if (domain.endsWith("/")) {
            domain = domain.substring(0, domain.length() - 1);
        }
        return domain + "/" + objectKey;
    }

    /**
     * 解析文件后缀名；若原始文件名不可用，则根据 contentType 推断。
     */
    private String resolveExtension(String originalFilename, String contentType) {
        if (StringUtils.hasText(originalFilename)) {
            int dotIndex = originalFilename.lastIndexOf('.');
            if (dotIndex >= 0 && dotIndex < originalFilename.length() - 1) {
                String ext = originalFilename.substring(dotIndex).toLowerCase(Locale.ROOT);
                if (ext.length() <= 10) {
                    return ext;
                }
            }
        }

        if (!StringUtils.hasText(contentType)) {
            return ".jpg";
        }
        return switch (contentType.toLowerCase(Locale.ROOT)) {
            case "image/png" -> ".png";
            case "image/gif" -> ".gif";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }
}
