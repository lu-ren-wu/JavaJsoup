package com.contentgen.module.hotspot.dto;

import lombok.Data;

import java.util.List;

/**
 * Python 爬虫提交热点数据的请求 DTO
 */
@Data
public class HotspotSaveRequest {

    /**
     * 热点数据列表
     */
    private List<HotspotData> items;

    @Data
    public static class HotspotData {
        /**
         * 热点标题
         */
        private String title;

        /**
         * 热点描述
         */
        private String description;

        /**
         * 热度值
         */
        private Integer hotValue;

        /**
         * 排名
         */
        private Integer rank;

        /**
         * 平台名称（如：抖音、微博）
         */
        private String platform;

        /**
         * 爬取时间（ISO 格式）
         */
        private String crawlTime;
    }
}
