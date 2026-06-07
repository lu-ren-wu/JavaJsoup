package com.contentgen.module.publish.wechat.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Article {
    private String title;
    private String content;
    private String digest;
    @JsonProperty("content_source_url")
    private String contentSourceUrl;
    @JsonProperty("thumb_media_id")
    private String thumbMediaId;
    @JsonProperty("need_open_comment")
    private Integer needOpenComment;
    @JsonProperty("only_fans_can_comment")
    private Integer onlyFansCanComment;
    private String author;
}
