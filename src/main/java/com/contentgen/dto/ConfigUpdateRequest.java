package com.contentgen.dto;

import lombok.Data;

/** 更新单条配置的请求体。 */
@Data
public class ConfigUpdateRequest {
    private String value;
}
