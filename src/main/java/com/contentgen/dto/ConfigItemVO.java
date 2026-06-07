package com.contentgen.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 单条配置的展示 VO。
 * 列表接口会按 isSecret 决定 value 是原值还是 "****"。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConfigItemVO {
    private String key;
    private String group;
    private String value;
    private String valueType;
    private String label;
    private String description;
    private String registerUrl;
    private Boolean isSecret;
    private Integer sortOrder;
    private Boolean isAdvanced;
    private LocalDateTime updatedAt;
}
