package com.contentgen.module.publish.service;

import com.contentgen.entity.PublishRecord;
import com.contentgen.repository.PublishRecordRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.LocalDateTime;

@Slf4j
@Service
public class PublishRecordService {

    @Autowired
    private PublishRecordRepository repository;

    public PublishRecord saveSuccess(Long contentId, String platform,
                                     String articleId, String articleUrl, String accountId) {
        PublishRecord r = new PublishRecord();
        r.setContentId(contentId);
        r.setPlatform(platform);
        r.setArticleId(articleId);
        r.setArticleUrl(articleUrl);
        r.setAccountId(accountId);
        r.setStatus("SUCCESS");
        r.setPublishTime(LocalDateTime.now());
        PublishRecord saved = repository.save(r);
        log.info("发布记录已保存: id={}, platform={}, articleId={}", saved.getId(), platform, articleId);
        return saved;
    }

    public PublishRecord saveFailure(Long contentId, String platform, String accountId, String reason) {
        PublishRecord r = new PublishRecord();
        r.setContentId(contentId);
        r.setPlatform(platform);
        r.setAccountId(accountId);
        r.setStatus("FAILED");
        r.setErrorMessage(truncate(reason, 500));
        r.setPublishTime(LocalDateTime.now());
        return repository.save(r);
    }

    public PublishRecord saveVideoSuccess(Long contentId, String platform,
                                          String articleId, String articleUrl, String accountId,
                                          String videoPath, Integer videoDuration,
                                          Integer videoWidth, Integer videoHeight,
                                          String coverUrl) {
        PublishRecord r = new PublishRecord();
        r.setContentId(contentId);
        r.setPlatform(platform);
        r.setArticleId(articleId);
        r.setArticleUrl(articleUrl);
        r.setAccountId(accountId);
        r.setStatus("SUCCESS");
        r.setMediaType("VIDEO");
        r.setVideoPath(videoPath);
        r.setVideoDuration(videoDuration);
        r.setVideoWidth(videoWidth);
        r.setVideoHeight(videoHeight);
        r.setCoverUrl(coverUrl);
        if (videoPath != null) {
            File f = new File(videoPath);
            if (f.exists()) r.setVideoSize(f.length());
        }
        r.setPublishTime(LocalDateTime.now());
        PublishRecord saved = repository.save(r);
        log.info("视频发布记录已保存: id={}, platform={}, duration={}s, size={}B",
                saved.getId(), platform, videoDuration, saved.getVideoSize());
        return saved;
    }

    private String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }
}
