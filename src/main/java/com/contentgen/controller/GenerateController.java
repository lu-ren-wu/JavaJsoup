package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.module.aigener.prompt.PromptTemplate;
import com.contentgen.module.aigener.service.ContentGeneratorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/generate")
@Slf4j
public class GenerateController {

    @Autowired
    private ContentGeneratorService contentGeneratorService;

    @Autowired
    private PromptTemplate promptTemplate;

    @PostMapping("/content")
    public Result<ContentGeneratorService.GenerateResult> generateContent(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "xiaohongshu") String platform) {
        log.info("生成内容请求: keyword={}, platform={}", keyword, platform);
        return Result.success(
                contentGeneratorService.generate(keyword, platform), "生成成功");
    }

    @PostMapping("/content/advanced")
    public Result<ContentGeneratorService.GenerateResult> generateContentAdvanced(
            @RequestBody Map<String, Object> request) {
        String keyword = (String) request.get("keyword");
        String platform = (String) request.getOrDefault("platform", "xiaohongshu");
        @SuppressWarnings("unchecked")
        Map<String, Object> extraParams = (Map<String, Object>)
                request.getOrDefault("params", new HashMap<>());

        log.info("高级生成内容请求: keyword={}, platform={}", keyword, platform);
        return Result.success(
                contentGeneratorService.generate(keyword, platform, extraParams),
                "生成成功");
    }

    @PostMapping("/content/template")
    public Result<ContentGeneratorService.GenerateResult> generateWithTemplate(
            @RequestBody Map<String, Object> request) {
        String keyword = (String) request.get("keyword");
        String templateName = (String) request.getOrDefault("template", "xiaohongshu");
        log.info("使用模板生成内容: keyword={}, template={}", keyword, templateName);
        return Result.success(
                contentGeneratorService.generateWithTemplate(keyword, templateName),
                "生成成功");
    }

    @GetMapping("/templates")
    public Result<Map<String, String>> getAllTemplates() {
        return Result.success(promptTemplate.getAllTemplates(), "获取成功");
    }

    @PostMapping("/templates")
    public Result<String> addTemplate(@RequestBody Map<String, String> request) {
        String name = request.get("name");
        String content = request.get("content");
        if (name == null || content == null) {
            return Result.error("模板名称和内容不能为空");
        }
        promptTemplate.addTemplate(name, content);
        return Result.success("添加成功");
    }

    @DeleteMapping("/templates/{name}")
    public Result<String> removeTemplate(@PathVariable String name) {
        boolean removed = promptTemplate.removeTemplate(name);
        return removed ? Result.success("删除成功") : Result.error("模板不存在");
    }

    @DeleteMapping("/cache")
    public Result<String> clearCache(@RequestParam(required = false) String platform,
                                       @RequestParam(required = false) String keyword) {
        if (platform != null && keyword != null) {
            contentGeneratorService.clearCache(platform, keyword);
            return Result.success("清除指定缓存成功");
        } else {
            contentGeneratorService.clearAllCache();
            return Result.success("清除所有缓存成功");
        }
    }
}
