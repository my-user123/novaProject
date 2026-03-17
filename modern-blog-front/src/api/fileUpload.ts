import request from './request';

/**
 * 上传业务类型。
 */
export type UploadBizType = 'avatar' | 'article_cover' | 'workspace_cover';

/**
 * 文件上传返回体。
 */
export interface FileUploadVO {
  url: string;
  key: string;
  bizType: UploadBizType;
  originalFilename?: string;
  size?: number;
}

export const fileUploadApi = {
  /**
   * 上传图片到后端，再由后端转存腾讯 COS。
   */
  uploadImage: (file: File, bizType: UploadBizType) => {
    const formData = new FormData();
    formData.append('file', file);
    return request.post<any, { data: FileUploadVO }>('/file/upload/image', formData, {
      params: { bizType },
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
  },
  /**
   * 上传用户头像。
   */
  uploadAvatar: (file: File) => {
    return fileUploadApi.uploadImage(file, 'avatar');
  },
  /**
   * 上传文章封面。
   */
  uploadArticleCover: (file: File) => {
    return fileUploadApi.uploadImage(file, 'article_cover');
  },
  /**
   * 上传专栏封面。
   */
  uploadWorkspaceCover: (file: File) => {
    return fileUploadApi.uploadImage(file, 'workspace_cover');
  },
};
