package com.contentgen.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 一组配置的容器，供前端按 group 渲染卡片。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigGroupVO {
    /** 分组 ID（ai / platform / media / ...） */
    private String group;
    /** 分组中文名（AI 模型服务 / 发布平台 / ...） */
    private String label;
    /** 该分组下所有配置项 */
    private List<ConfigItemVO> items;
}
