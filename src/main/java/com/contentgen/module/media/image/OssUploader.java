package com.contentgen.module.media.image;

import java.io.InputStream;
import java.util.Map;

/**
 * OSS 对象存储上传接口。
 *
 * 用于将网络图片本地化存储到 OSS，防止原图失效导致文章违规。
 * 支持阿里云 OSS、腾讯云 COS、MinIO 等兼容 S3 协议的对象存储。
 */
public interface OssUploader {

    /**
     * 上传文件到 OSS。
     *
     * @param bucketName  Bucket 名称
     * @param objectKey   对象键（含路径，如 "images/2026/06/abc123.jpg"）
     * @param inputStream 文件输入流
     * @param contentType MIME 类型（如 "image/jpeg"）
     * @return 文件的公开访问 URL
     */
    String upload(String bucketName, String objectKey, InputStream inputStream, String contentType);

    /**
     * 上传文件到默认 Bucket。
     */
    String uploadToDefaultBucket(String objectKey, InputStream inputStream, String contentType);

    /**
     * 删除 OSS 中的文件。
     */
    boolean delete(String bucketName, String objectKey);

    /**
     * 获取文件的公开访问 URL。
     */
    String getUrl(String bucketName, String objectKey);

    /**
     * 验证 OSS 配置是否有效。
     */
    boolean validate();

    /**
     * 获取上传统计信息。
     */
    Map<String, Object> getStats();
}
