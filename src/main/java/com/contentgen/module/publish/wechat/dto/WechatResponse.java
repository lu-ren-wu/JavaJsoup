package com.contentgen.module.publish.wechat.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class WechatResponse {

    @JsonProperty("errcode")
    private Integer errCode = 0;

    @JsonProperty("errmsg")
    private String errMsg = "ok";

    @JsonProperty("media_id")
    private String mediaId;

    @JsonProperty("publish_id")
    private String publishId;

    @JsonProperty("publish_status")
    private Integer publishStatus;

    @JsonProperty("article_id")
    private String articleId;

    private Object data;
}
