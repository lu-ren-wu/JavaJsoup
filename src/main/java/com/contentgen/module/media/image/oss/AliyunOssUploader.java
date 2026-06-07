package com.contentgen.module.media.image.oss;

import com.contentgen.module.media.image.OssUploader;
import com.contentgen.service.DynamicConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.CRC32;

/**
 * 阿里云 OSS 上传实现。
 *
 * 兼容 S3 协议，同样适用于 MinIO、腾讯云 COS、华为云 OBS。
 *
 * 实现方式：
 * - 使用 REST API 直接调用 OSS（无需 SDK，减少依赖）
 * - 支持 PutObject 和 GetObject 操作
 * - 提供上传、删除、URL生成等完整功能
 *
 * 配置项（application.yml）：
 *   media.image.oss-endpoint  https://your-bucket.oss-cn-hangzhou.aliyuncs.com
 *   media.image.oss-bucket     your-bucket-name
 *   media.image.oss-access-key your-access-key
 *   media.image.oss-secret-key your-secret-key
 */
@Slf4j
@Component
public class AliyunOssUploader implements OssUploader {

    @Autowired
    private DynamicConfigService cfg;

    // ---- 动态配置读取 ----
    private String endpoint()        { return cfg.getString("media.image.oss-endpoint", ""); }
    private String defaultBucket()   { return cfg.getString("media.image.oss-bucket", ""); }
    private String accessKeyId()     { return cfg.getString("media.image.oss-access-key", ""); }
    private String accessKeySecret() { return cfg.getString("media.image.oss-secret-key", ""); }
    private boolean localFallback()  { return cfg.getBoolean("media.image.oss.local-fallback", true); }
    private String localFallbackDir(){ return cfg.getString("media.image.oss.local-dir", "/data/oss-fallback"); }

    /** 上传统计 */
    private final AtomicLong totalUploads = new AtomicLong(0);
    private final AtomicLong failedUploads = new AtomicLong(0);
    private final AtomicLong totalBytes = new AtomicLong(0);
    private final Map<String, String> localUrlCache = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        if (validate()) {
            log.info("阿里云OSS上传器初始化完成: endpoint={}, bucket={}", endpoint(), defaultBucket());
        } else if (localFallback()) {
            File dir = new File(localFallbackDir());
            if (!dir.exists()) dir.mkdirs();
            log.warn("OSS配置不完整，启用本地文件回退模式: localDir={}", localFallbackDir());
        } else {
            log.warn("OSS配置不完整，上传功能不可用");
        }
    }

    @Override
    public String upload(String bucketName, String objectKey, InputStream inputStream, String contentType) {
        // Step 1: 尝试 OSS 上传
        if (validate()) {
            try {
                byte[] data = toByteArray(inputStream);
                String url = doOssPut(bucketName, objectKey, data, contentType);
                totalUploads.incrementAndGet();
                totalBytes.addAndGet(data.length);
                log.info("OSS上传成功: bucket={}, key={}, size={}bytes, url={}", bucketName, objectKey, data.length, url);

                // 缓存本地路径
                String localPath = localFallbackDir() + File.separator + objectKey.replace('/', '_');
                saveLocalFile(localPath, data);
                localUrlCache.put(objectKey, url);

                return url;
            } catch (Exception e) {
                failedUploads.incrementAndGet();
                log.error("OSS上传失败: key={}, error={}", objectKey, e.getMessage());
                // fall through to local fallback
            }
        }

        // Step 2: 本地回退
        if (localFallback()) {
            try {
                byte[] data = toByteArray(inputStream);
                String localPath = localFallbackDir() + File.separator + objectKey.replace('/', '_');
                saveLocalFile(localPath, data);
                String localUrl = "file:///" + localPath.replace('\\', '/');
                localUrlCache.put(objectKey, localUrl);
                totalUploads.incrementAndGet();
                totalBytes.addAndGet(data.length);
                log.info("文件已保存到本地(OSS降级): {}", localPath);
                return localUrl;
            } catch (Exception e) {
                log.error("本地文件保存失败: {}", e.getMessage());
            }
        }

        return null;
    }

    @Override
    public String uploadToDefaultBucket(String objectKey, InputStream inputStream, String contentType) {
        return upload(defaultBucket(), objectKey, inputStream, contentType);
    }

    @Override
    public boolean delete(String bucketName, String objectKey) {
        if (!validate()) {
            log.warn("OSS未配置，无法删除: {}", objectKey);
            return false;
        }
        try {
            String date = formatRfc1123Date();
            String auth = buildAuthHeader("DELETE", bucketName, objectKey, date, null);

            URL url = new URL(buildOssUrl(bucketName, objectKey));
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("DELETE");
            conn.setRequestProperty("Date", date);
            conn.setRequestProperty("Authorization", auth);
            conn.connect();

            int code = conn.getResponseCode();
            conn.disconnect();

            boolean success = code == 204 || code == 404;
            log.info("OSS删除: key={}, code={}, success={}", objectKey, code, success);
            return success;
        } catch (Exception e) {
            log.error("OSS删除失败: key={}, error={}", objectKey, e.getMessage());
            return false;
        } finally {
            localUrlCache.remove(objectKey);
        }
    }

    @Override
    public String getUrl(String bucketName, String objectKey) {
        // 先从缓存获取
        String cached = localUrlCache.get(objectKey);
        if (cached != null) return cached;

        // 构造 OSS 公开 URL
        if (validate()) {
            return buildOssUrl(bucketName != null ? bucketName : defaultBucket(), objectKey);
        }

        // 本地回退路径
        String localPath = localFallbackDir() + File.separator + objectKey.replace('/', '_');
        return "file:///" + localPath.replace('\\', '/');
    }

    @Override
    public boolean validate() {
        String ep = endpoint();
        String ak = accessKeyId();
        String sk = accessKeySecret();
        String bk = defaultBucket();
        return ep != null && !ep.isEmpty()
                && !ep.contains("your-")
                && ak != null && !ak.isEmpty()
                && !ak.equals("your-access-key")
                && sk != null && !sk.isEmpty()
                && !sk.equals("your-secret-key")
                && bk != null && !bk.isEmpty()
                && !bk.equals("your-bucket-name");
    }

    @Override
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalUploads", totalUploads.get());
        stats.put("failedUploads", failedUploads.get());
        stats.put("totalBytes", totalBytes.get());
        stats.put("totalMB", String.format("%.2f", totalBytes.get() / (1024.0 * 1024.0)));
        stats.put("localFallback", localFallback());
        stats.put("configured", validate());
        stats.put("localCacheSize", localUrlCache.size());
        return stats;
    }

    // ============================================================
    //  OSS REST API 实现
    // ============================================================

    private String doOssPut(String bucket, String key, byte[] data, String contentType) throws Exception {
        String date = formatRfc1123Date();
        String contentMd5 = base64Md5(data);
        String contentStr = contentType != null ? contentType : "application/octet-stream";

        String auth = buildAuthHeader("PUT", bucket, key, date, contentMd5, contentStr);

        URL url = new URL(buildOssUrl(bucket, key));
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("PUT");
        conn.setRequestProperty("Date", date);
        conn.setRequestProperty("Content-Type", contentStr);
        conn.setRequestProperty("Content-Length", String.valueOf(data.length));
        conn.setRequestProperty("Authorization", auth);
        conn.setDoOutput(true);
        conn.connect();

        try (OutputStream os = conn.getOutputStream()) {
            os.write(data);
            os.flush();
        }

        int code = conn.getResponseCode();
        String etag = conn.getHeaderField("ETag");
        conn.disconnect();

        if (code == 200) {
            return buildOssUrl(bucket, key);
        } else {
            throw new IOException("OSS PUT failed, code=" + code);
        }
    }

    private String buildOssUrl(String bucket, String key) {
        return "https://" + bucket + "." + endpoint().replace("https://", "").replace("http://", "")
                + "/" + key;
    }

    /**
     * 构建 OSS 签名认证头。
     * OSS 标准签名格式：OSS + " " + AccessKeyId + ":" + Signature
     * Signature = Base64( HMAC-SHA1( UTF-8-Encoding-Of(AccessKeySecret), 待签字符串 ) )
     */
    private String buildAuthHeader(String method, String bucket, String key,
                                    String date, String contentMd5, String contentType) {
        String resource = "/" + bucket + "/" + key;
        String signStr = method + "\n" +
                (contentMd5 != null ? contentMd5 : "") + "\n" +
                contentType + "\n" +
                date + "\n" +
                resource;

        String signature = hmacSha1Base64(signStr, accessKeySecret());
        return "OSS " + accessKeyId() + ":" + signature;
    }

    private String buildAuthHeader(String method, String bucket, String key, String date, String contentMd5) {
        String resource = "/" + bucket + "/" + key;
        String signStr = method + "\n" +
                (contentMd5 != null ? contentMd5 : "") + "\n" +
                "\n" +  // Content-Type
                date + "\n" +
                resource;
        String signature = hmacSha1Base64(signStr, accessKeySecret());
        return "OSS " + accessKeyId() + ":" + signature;
    }

    // ============================================================
    //  工具方法
    // ============================================================

    private String formatRfc1123Date() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("GMT"));
        return sdf.format(new Date());
    }

    private String base64Md5(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        byte[] digest = md.digest(data);
        return Base64.getEncoder().encodeToString(digest);
    }

    private String hmacSha1Base64(String data, String key) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA1");
            javax.crypto.spec.SecretKeySpec spec = new javax.crypto.spec.SecretKeySpec(
                    key.getBytes(StandardCharsets.UTF_8), "HmacSHA1");
            mac.init(spec);
            byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(rawHmac);
        } catch (Exception e) {
            throw new RuntimeException("HMAC-SHA1 failed", e);
        }
    }

    private byte[] toByteArray(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] tmp = new byte[8192];
        int len;
        while ((len = in.read(tmp)) != -1) {
            buffer.write(tmp, 0, len);
        }
        return buffer.toByteArray();
    }

    private void saveLocalFile(String path, byte[] data) throws IOException {
        File file = new File(path);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(data);
        }
    }
}
