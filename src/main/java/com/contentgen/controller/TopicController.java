package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.entity.Topic;
import com.contentgen.module.topic.hotword.HotWordService;
import com.contentgen.module.topic.hotword.HotWordSource;
import com.contentgen.module.topic.source.AiRecommendSource;
import com.contentgen.module.topic.source.TopicSource;
import com.contentgen.repository.TopicRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 选题管理 API。
 *
 * 取代旧版"热点爬取"的概念——选题来自运营人员的判断，
 * AI 只做辅助推荐，核心决策由人完成。
 */
@RestController
@RequestMapping("/topics")
@Slf4j
public class TopicController {

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private AiRecommendSource aiRecommendSource;

    @Autowired(required = false)
    private HotWordService hotWordService;

    // ============================================================
    //  选题 CRUD
    // ============================================================

    @GetMapping
    public Result<List<Topic>> listTopics(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String platform) {
        List<Topic> topics;
        if (status != null && platform != null) {
            topics = topicRepository.findByStatusAndTargetPlatform(status, platform);
        } else if (status != null) {
            topics = topicRepository.findByStatus(status);
        } else if (platform != null) {
            topics = topicRepository.findByTargetPlatform(platform);
        } else {
            topics = topicRepository.findAll();
        }
        return Result.success(topics, "获取成功");
    }

    @GetMapping("/{id}")
    public Result<Topic> getTopic(@PathVariable Long id) {
        return topicRepository.findById(id)
                .map(t -> Result.success(t, "获取成功"))
                .orElse(Result.error("选题不存在"));
    }

    @PostMapping
    public Result<Topic> createTopic(@RequestBody Topic topic) {
        if (topic.getTitle() == null || topic.getTitle().isEmpty()) {
            return Result.error("选题标题不能为空");
        }
        topic.setStatus("DRAFT");
        if (topic.getSourceType() == null) topic.setSourceType("MANUAL");
        Topic saved = topicRepository.save(topic);
        log.info("创建选题: id={}, title='{}', platform={}", saved.getId(), saved.getTitle(), saved.getTargetPlatform());
        return Result.success(saved, "创建成功");
    }

    @PutMapping("/{id}")
    public Result<Topic> updateTopic(@PathVariable Long id, @RequestBody Topic topic) {
        return topicRepository.findById(id).map(existing -> {
            if (topic.getTitle() != null) existing.setTitle(topic.getTitle());
            if (topic.getDescription() != null) existing.setDescription(topic.getDescription());
            if (topic.getTargetPlatform() != null) existing.setTargetPlatform(topic.getTargetPlatform());
            if (topic.getAngles() != null) existing.setAngles(topic.getAngles());
            if (topic.getKeywords() != null) existing.setKeywords(topic.getKeywords());
            if (topic.getStatus() != null) existing.setStatus(topic.getStatus());
            if (topic.getHeatScore() != null) existing.setHeatScore(topic.getHeatScore());
            topicRepository.save(existing);
            return Result.success(existing, "更新成功");
        }).orElse(Result.error("选题不存在"));
    }

    @DeleteMapping("/{id}")
    public Result<String> deleteTopic(@PathVariable Long id) {
        if (topicRepository.existsById(id)) {
            topicRepository.deleteById(id);
            return Result.success("删除成功");
        }
        return Result.error("选题不存在");
    }

    // ============================================================
    //  AI 推荐
    // ============================================================

    @GetMapping("/recommendations")
    public Result<List<TopicSource.TopicSuggestion>> getRecommendations(
            @RequestParam(defaultValue = "5") int count) {
        return Result.success(aiRecommendSource.getSuggestions(count), "获取成功");
    }

    @PostMapping("/recommendations/apply")
    public Result<List<Topic>> applyRecommendations(@RequestBody List<TopicSource.TopicSuggestion> suggestions) {
        List<Topic> created = suggestions.stream().map(s -> {
            Topic topic = new Topic();
            topic.setTitle(s.getTitle());
            topic.setDescription(s.getDescription());
            topic.setTargetPlatform(s.getSuggestedPlatform());
            topic.setAngles(String.join(", ", s.getSuggestedAngles()));
            topic.setKeywords(String.join(", ", s.getKeywords()));
            topic.setHeatScore(s.getHeatScore());
            topic.setSourceType("AI_RECOMMEND");
            topic.setStatus("DRAFT");
            return topicRepository.save(topic);
        }).collect(java.util.stream.Collectors.toList());
        log.info("应用 {} 条AI推荐选题", created.size());
        return Result.success(created, "应用成功");
    }

    // ============================================================
    //  行业热词
    // ============================================================

    @GetMapping("/hotwords")
    public Result<List<HotWordService.AggregatedHotWord>> getHotWords(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "50") int count) {
        if (hotWordService == null) {
            return Result.error("热词服务未配置");
        }
        return Result.success(hotWordService.getHotWords(category, count), "获取成功");
    }

    @PostMapping("/hotwords/refresh")
    public Result<String> refreshHotWords() {
        if (hotWordService == null) {
            return Result.error("热词服务未配置");
        }
        hotWordService.refresh();
        return Result.success("热词刷新任务已提交");
    }

    @PostMapping("/hotwords/create-topics")
    public Result<List<Topic>> createTopicsFromHotWords(@RequestBody Map<String, Object> request) {
        if (hotWordService == null) {
            return Result.error("热词服务未配置");
        }
        @SuppressWarnings("unchecked")
        List<String> words = (List<String>) request.get("words");
        String platform = (String) request.getOrDefault("platform", "通用");
        if (words == null || words.isEmpty()) {
            return Result.error("请选择至少一个热词");
        }
        List<Topic> created = hotWordService.createTopicsFromHotWords(words, platform);
        return Result.success(created, "已创建 " + created.size() + " 个选题");
    }

    @GetMapping("/hotwords/sources")
    public Result<List<HotWordSource.SourceStats>> getHotWordSourceStats() {
        if (hotWordService == null) {
            return Result.error("热词服务未配置");
        }
        return Result.success(hotWordService.getSourceStats(), "获取成功");
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats() {
        List<Topic> all = topicRepository.findAll();
        long draftCount = all.stream().filter(t -> "DRAFT".equals(t.getStatus())).count();
        long publishedCount = all.stream().filter(t -> "PUBLISHED".equals(t.getStatus())).count();
        long manualCount = all.stream().filter(t -> "MANUAL".equals(t.getSourceType())).count();
        long aiCount = all.stream().filter(t -> "AI_RECOMMEND".equals(t.getSourceType())).count();

        Map<String, Object> stats = new java.util.LinkedHashMap<>();
        stats.put("total", all.size());
        stats.put("draft", draftCount);
        stats.put("published", publishedCount);
        stats.put("manualTopics", manualCount);
        stats.put("aiRecommended", aiCount);
        return Result.success(stats, "获取成功");
    }
}
