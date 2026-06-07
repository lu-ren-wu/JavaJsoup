package com.contentgen.module.topic.source;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * 手动选题来源。
 *
 * 运营人员直接在工作台输入选题信息。
 * 这是最主要的选题方式——好内容来自人的判断，而非机器的抓取。
 */
@Slf4j
@Component
public class ManualTopicSource implements TopicSource {

    @Override
    public String getSourceType() {
        return "MANUAL";
    }

    @Override
    public List<TopicSuggestion> getSuggestions(int count) {
        // 手动选题不需要"建议"——运营人员直接创建
        return Collections.emptyList();
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}
