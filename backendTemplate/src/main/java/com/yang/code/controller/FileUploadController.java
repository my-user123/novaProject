package com.yang.code.controller;

import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.Result;
import com.yang.code.common.result.ResultCode;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.enums.UploadBizType;
import com.yang.code.domain.vo.FileUploadVO;
import com.yang.code.service.ObjectStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传控制器（腾讯 COS）。
 */
@RestController
@RequestMapping("/file/upload")
@RequiredArgsConstructor
public class FileUploadController {

    private final ObjectStorageService objectStorageService;

    /**
     * 上传图片到腾讯 COS。
     *
     * @param file    图片文件
     * @param bizType 业务类型：avatar/article_cover/workspace_cover
     * @return 上传结果（包含 url 和 key）
     */
    @PostMapping("/image")
    public Result<FileUploadVO> uploadImage(@RequestPart("file") MultipartFile file,
                                            @RequestParam("bizType") String bizType) {
        UploadBizType uploadBizType = UploadBizType.fromCode(bizType);
        if (uploadBizType == null)
            throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "bizType 非法，支持: avatar/article_cover/workspace_cover");
        Long currentUserId = SecurityUtils.getCurrentUserId();
        FileUploadVO uploadVO = objectStorageService.upload(file, uploadBizType, currentUserId);
        return Result.success(uploadVO);
    }
}

