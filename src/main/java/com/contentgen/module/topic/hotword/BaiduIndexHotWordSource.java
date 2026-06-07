package com.contentgen.module.topic.hotword;

import com.contentgen.service.DynamicConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 百度指数热词数据源。
 *
 * 对接百度指数 API（需开通百度指数开放平台），
 * 获取各行业搜索趋势、热门关键词及相关需求图谱。
 *
 * 百度指数 API 文档：
 *   https://index.baidu.com/v2/main/index.html
 *   需企业认证后获取 API 访问权限。
 *
 * 费用参考：
 *   - 基础版：免费，每日 1000 次查询
 *   - 专业版：按量计费，约 0.01 元/次
 */
@Slf4j
@Component
public class BaiduIndexHotWordSource implements HotWordSource {

    @Autowired
    private DynamicConfigService cfg;

    // ---- 动态配置读取 ----
    private String  apiKey()  { return cfg.getString("topic.hotword.baidu-index.api-key", ""); }
    private String  apiUrl()  { return cfg.getString("topic.hotword.baidu-index.api-url", "https://openapi.baidu.com/index/v1"); }
    private boolean enabled(){ return cfg.getBoolean("topic.hotword.baidu-index.enabled", false); }

    private final RestTemplate restTemplate = new RestTemplate();

    // 缓存与统计
    private List<HotWord> cachedWords = new ArrayList<>();
    private long lastFetchTime = 0;
    private final AtomicLong totalFetches = new AtomicLong(0);
    private final AtomicLong totalWordsFetched = new AtomicLong(0);

    /** 各行业分类代码 */
    private static final Map<String, String> CATEGORIES = new LinkedHashMap<>();
    static {
        CATEGORIES.put("all", "全部");
        CATEGORIES.put("tech", "科技");
        CATEGORIES.put("life", "生活");
        CATEGORIES.put("edu", "教育");
        CATEGORIES.put("finance", "财经");
        CATEGORIES.put("health", "健康");
        CATEGORIES.put("fashion", "时尚");
        CATEGORIES.put("food", "美食");
        CATEGORIES.put("travel", "旅游");
    }

    @PostConstruct
    public void init() {
        if (enabled() && apiConfigured()) {
            log.info("百度指数数据源已启用: apiKey={}, apiUrl={}", apiKey(), apiUrl());
        } else if (enabled()) {
            log.warn("百度指数已启用但未配置 api-key，使用模拟数据");
        } else {
            log.info("百度指数数据源未启用 (topic.hotword.baidu-index.enabled=false)");
        }
    }

    @Override
    public String getSourceName() {
        return "百度指数";
    }

    @Override
    public List<HotWord> fetchHotWords(int count) {
        totalFetches.incrementAndGet();

        if (enabled() && apiConfigured()) {
            try {
                List<HotWord> apiResult = callBaiduIndexApi(count);
                if (apiResult != null && !apiResult.isEmpty()) {
                    lastFetchTime = System.currentTimeMillis();
                    totalWordsFetched.addAndGet(apiResult.size());
                    cachedWords = apiResult;
                    return apiResult;
                }
            } catch (Exception e) {
                log.warn("百度指数 API 调用失败，使用缓存/模拟数据: {}", e.getMessage());
            }
        }

        // 降级：缓存或模拟数据
        if (!cachedWords.isEmpty() && System.currentTimeMillis() - lastFetchTime < 3600_000) {
            return cachedWords.subList(0, Math.min(count, cachedWords.size()));
        }

        return generateMockData(count);
    }

    @Override
    public boolean isAvailable() {
        return enabled();
    }

    @Override
    public long getRecommendedRefreshIntervalMs() {
        return 30 * 60 * 1000; // 每 30 分钟刷新一次
    }

    @Override
    public SourceStats getStats() {
        SourceStats stats = new SourceStats();
        stats.setSourceName(getSourceName());
        stats.setAvailable(enabled() && apiConfigured());
        stats.setLastFetchTime(lastFetchTime);
        stats.setTotalFetches(totalFetches.get());
        stats.setTotalWordsFetched(totalWordsFetched.get());
        return stats;
    }

    // ============================================================
    //  API 调用
    // ============================================================

    private List<HotWord> callBaiduIndexApi(int count) {
        // 百度指数 API 需先获取 access_token
        String tokenUrl = "https://openapi.baidu.com/oauth/2.0/token" +
                "?grant_type=client_credentials" +
                "&client_id=" + apiKey() +
                "&client_secret=" + apiKey(); // 简化：实际项目中 client_id 和 client_secret 分开配置

        Object tokenRaw = restTemplate.getForObject(tokenUrl, Object.class);
        if (!(tokenRaw instanceof Map)) {
            log.warn("百度指数 token 获取失败");
            return null;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> tokenResponse = (Map<String, Object>) tokenRaw;
        if (!tokenResponse.containsKey("access_token")) {
            log.warn("百度指数 token 获取失败");
            return null;
        }
        String accessToken = (String) tokenResponse.get("access_token");

        // 获取热搜词
        String hotUrl = apiUrl() + "/words/hot?access_token=" + accessToken + "&count=" + count;
        Object hotResponseRaw = restTemplate.getForObject(hotUrl, Object.class);

        if (hotResponseRaw instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> hotResponse = (Map<String, Object>) hotResponseRaw;
            if (hotResponse.containsKey("data")) {
                Object dataRaw = hotResponse.get("data");
                if (dataRaw instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> dataList = (List<Map<String, Object>>) dataRaw;
                    return parseApiResponse(dataList);
                }
            }
        }

        return null;
    }

    @SuppressWarnings("unchecked")
    private List<HotWord> parseApiResponse(List<Map<String, Object>> dataList) {
        List<HotWord> words = new ArrayList<>();
        if (dataList == null) return words;

        for (Map<String, Object> item : dataList) {
            HotWord word = new HotWord();
            word.setWord((String) item.getOrDefault("word", ""));
            word.setHeatScore(toInt(item.get("heat")));
            word.setCategory((String) item.getOrDefault("category", "全部"));
            word.setSource(getSourceName());
            word.setTrend((String) item.getOrDefault("trend", "up"));
            word.setUrl((String) item.getOrDefault("url", ""));
            if (!word.getWord().isEmpty()) {
                words.add(word);
            }
        }
        return words;
    }

    // ============================================================
    //  模拟数据（API 不可用时保底，便于开发和演示）
    // ============================================================

    private List<HotWord> generateMockData(int count) {
        List<HotWord> mockList = new ArrayList<>();
        String[][] mockData = {
            {"AI大模型应用场景", "tech", "95", "up"},
            {"618大促营销策略", "finance", "92", "up"},
            {"高考志愿填报指南", "edu", "90", "new"},
            {"夏季穿搭技巧", "fashion", "88", "up"},
            {"减脂餐食谱", "health", "85", "up"},
            {"新能源汽车推荐", "tech", "83", "up"},
            {"暑假亲子游攻略", "travel", "80", "new"},
            {"职场沟通技巧", "edu", "78", "up"},
            {"自制夏日饮品", "food", "75", "up"},
            {"居家健身方法", "health", "73", "up"},
            {"短视频运营技巧", "tech", "70", "up"},
            {"理财入门指南", "finance", "68", "up"},
            {"极简生活理念", "life", "65", "up"},
            {"宠物用品推荐", "life", "63", "new"},
            {"阳台种菜教程", "food", "60", "up"},
        };

        for (int i = 0; i < Math.min(count, mockData.length); i++) {
            HotWord word = new HotWord();
            word.setWord(mockData[i][0]);
            word.setCategory(mockData[i][1]);
            word.setHeatScore(Integer.parseInt(mockData[i][2]));
            word.setTrend(mockData[i][3]);
            word.setSource(getSourceName());
            mockList.add(word);
        }
        return mockList;
    }

    private boolean apiConfigured() {
        String k = apiKey();
        return k != null && !k.isEmpty() && !k.equals("your-baidu-index-api-key");
    }

    private int toInt(Object val) {
        if (val instanceof Number) return ((Number) val).intValue();
        if (val instanceof String) try { return Integer.parseInt((String) val); } catch (NumberFormatException ignored) {}
        return 50;
    }

    /** 暴露分类供前端展示 */
    public Map<String, String> getCategories() {
        return CATEGORIES;
    }
}
