package com.yang.code.service;

import com.yang.code.domain.enums.UploadBizType;
import com.yang.code.domain.vo.FileUploadVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 对象存储服务接口。
 */
public interface ObjectStorageService {

    /**
     * 上传文件到对象存储并返回访问信息。
     *
     * @param file          上传文件
     * @param bizType       上传业务类型
     * @param currentUserId 当前用户 ID（用于归档路径）
     * @return 上传结果
     */
    FileUploadVO upload(MultipartFile file, 
        UploadBizType bizType, 
        Long currentUserId);
}

