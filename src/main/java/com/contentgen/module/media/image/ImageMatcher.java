package com.contentgen.module.media.image;

import com.contentgen.module.media.image.oss.AliyunOssUploader;
import com.contentgen.service.DynamicConfigService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class ImageMatcher {

    @Autowired(required = false)
    private AliyunOssUploader ossUploader;

    @Autowired
    private DynamicConfigService cfg;

    // ---- 动态配置读取 ----
    private String ossEndpoint()     { return cfg.getString("media.image.oss-endpoint", ""); }
    private String ossBucket()       { return cfg.getString("media.image.oss-bucket", ""); }
    private String ossAccessKey()    { return cfg.getString("media.image.oss-access-key", ""); }
    private String ossSecretKey()    { return cfg.getString("media.image.oss-secret-key", ""); }
    private boolean ossUploadEnabled(){ return cfg.getBoolean("media.image.oss.upload-enabled", false); }
    private String localImageDir()   { return cfg.getString("media.image.local-dir", "/data/images"); }

    private static final Pattern IMAGE_URL_PATTERN =
        Pattern.compile("https?://[^\\s<>\"']+\\.(jpg|jpeg|png|gif|webp)", Pattern.CASE_INSENSITIVE);

    @PostConstruct
    public void init() {
        File dir = new File(localImageDir());
        if (!dir.exists()) dir.mkdirs();
        if (ossUploadEnabled() && ossUploader != null && ossUploader.validate()) {
            log.info("图片处理模块初始化完成，OSS上传已开启: endpoint={}, bucket={}", ossEndpoint(), ossBucket());
        } else if (ossUploadEnabled()) {
            log.warn("OSS上传已开启但配置不完整，将回退到本地存储: dir={}", localImageDir());
        } else {
            log.info("图片处理模块初始化完成，使用本地存储: dir={}", localImageDir());
        }
    }

    public MatchResult matchImages(String content, String keyword, int count) {
        MatchResult result = new MatchResult();
        result.setKeyword(keyword);
        result.setCount(count);

        List<String> matchedUrls = new ArrayList<>();

        List<String> searchKeywords = extractKeywords(content, keyword);
        for (String kw : searchKeywords) {
            if (matchedUrls.size() >= count) break;
            String url = generateImageUrl(kw);
            matchedUrls.add(url);
        }

        while (matchedUrls.size() < count) {
            String url = generateImageUrl(keyword + " " + matchedUrls.size());
            matchedUrls.add(url);
        }

        result.setImageUrls(matchedUrls);
        result.setSuccess(true);

        return result;
    }

    private List<String> extractKeywords(String content, String keyword) {
        List<String> keywords = new ArrayList<>();
        keywords.add(keyword);

        String[] words = content.split("[，,。.！!？?\\s]+");
        for (String word : words) {
            if (word.length() >= 2 && word.length() <= 8 && !keywords.contains(word)) {
                keywords.add(word);
            }
            if (keywords.size() >= 5) break;
        }

        return keywords;
    }

    private String generateImageUrl(String keyword) {
        String encoded = keyword.replace(" ", "+");
        return "https://source.unsplash.com/800x600/?" + encoded;
    }

    public boolean downloadImage(String imageUrl, String localPath) {
        try {
            URL url = new URL(imageUrl);
            InputStream in = url.openStream();
            FileOutputStream out = new FileOutputStream(new File(localPath));

            byte[] buffer = new byte[4096];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }

            in.close();
            out.close();
            log.info("图片下载成功: {} -> {}", imageUrl, localPath);
            return true;
        } catch (Exception e) {
            log.error("图片下载失败: {} -> {}: {}", imageUrl, localPath, e.getMessage());
            return false;
        }
    }

    /**
     * 下载图片到本地，如果启用了OSS则同时上传到OSS。
     *
     * @param imageUrl  网络图片URL
     * @param outputDir 本地输出目录
     * @return 图片的最终访问路径（本地路径 或 OSS URL）
     */
    public String downloadToLocal(String imageUrl, String outputDir) {
        String fileName = UUID.randomUUID().toString() + ".jpg";
        String localPath = outputDir + File.separator + fileName;

        if (!downloadImage(imageUrl, localPath)) {
            return null;
        }

        // 如果启用了 OSS，上传到 OSS 并返回 OSS URL
        if (ossUploadEnabled() && ossUploader != null) {
            try {
                String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
                String objectKey = "images/" + datePath + "/" + fileName;
                File localFile = new File(localPath);
                String ossUrl = ossUploader.uploadToDefaultBucket(objectKey,
                        new FileInputStream(localFile), "image/jpeg");
                if (ossUrl != null) {
                    log.info("图片已同步到OSS: local={}, oss={}", localPath, ossUrl);
                    return ossUrl; // 返回 OSS URL 而非本地路径
                }
            } catch (Exception e) {
                log.warn("OSS上传失败，返回本地路径: {}", e.getMessage());
            }
        }

        return localPath;
    }

    /**
     * 自动配图并做图片本地化存储到OSS。
     *
     * 匹配文章正文语义 -> 下载 Unsplash 图片 -> 上传到 OSS（可选）
     * 返回的 MatchResult 中 imageUrls 为 OSS URL（或本地路径）。
     */
    public MatchResult matchWithLocalization(String content, String keyword, int count) {
        MatchResult matchResult = matchImages(content, keyword, count);
        if (!matchResult.isSuccess()) return matchResult;

        List<String> localizedUrls = new ArrayList<>();
        for (String imgUrl : matchResult.getImageUrls()) {
            String localizedUrl = downloadToLocal(imgUrl, localImageDir());
            if (localizedUrl != null) {
                localizedUrls.add(localizedUrl);
            } else {
                localizedUrls.add(imgUrl); // 下载失败时保留原始URL
            }
        }
        matchResult.setImageUrls(localizedUrls);
        matchResult.setCount(localizedUrls.size());
        return matchResult;
    }

    public boolean validateImageUrl(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        return IMAGE_URL_PATTERN.matcher(url).find();
    }

    public String extractImageUrls(String htmlContent) {
        List<String> urls = new ArrayList<>();
        Matcher matcher = IMAGE_URL_PATTERN.matcher(htmlContent);
        while (matcher.find()) {
            urls.add(matcher.group());
        }
        return String.join("\n", urls);
    }

    @Data
    public static class MatchResult {
        private String keyword;
        private int count;
        private List<String> imageUrls;
        private boolean success;
        private String error;
    }
}