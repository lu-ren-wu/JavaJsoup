package com.contentgen.module.publish.filter;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Component
@Slf4j
public class SensitiveWordFilter {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
    private static final Pattern PHONE_PATTERN = Pattern.compile("1[3-9]\\d{9}");
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s]+");

    private final Set<String> sensitiveWords = ConcurrentHashMap.newKeySet();
    private final Set<String> customSensitiveWords = ConcurrentHashMap.newKeySet();

    @PostConstruct
    public void init() {
        loadDefaultSensitiveWords();
        log.info("敏感词过滤器初始化完成，共加载 {} 个敏感词", sensitiveWords.size());
    }

    private void loadDefaultSensitiveWords() {
        Set<String> words = new HashSet<>();

        words.add("赌博");
        words.add("赌场");
        words.add("彩票");
        words.add("诈骗");
        words.add("非法集资");
        words.add("传销");
        words.add("色情");
        words.add("低俗");
        words.add("暴力");
        words.add("血腥");
        words.add("毒品");
        words.add("大麻");
        words.add("摇头丸");
        words.add("博彩");
        words.add("裸聊");
        words.add("援交");
        words.add("一夜情");
        words.add("红灯区");
        words.add("成人网站");
        words.add("赌场");
        words.add("老虎机");
        words.add("百家乐");
        words.add("时时彩");
        words.add("双色球");
        words.add("竞彩");
        words.add("香港赛马");
        words.add("赌球");
        words.add("网赌");
        words.add("虚拟币");
        words.add("区块链");
        words.add("ICO");
        words.add("空气币");
        words.add("传销币");
        words.add("资金盘");
        words.add("庞氏骗局");
        words.add("刷单");
        words.add("黑产");
        words.add("盗号");
        words.add("木马");
        words.add("病毒");
        words.add("黑客");
        words.add("外挂");
        words.add("私服");
        words.add("外挂");
        words.add("假药");
        words.add("仿制药");
        words.add("伟哥");
        words.add("催情");
        words.add("迷药");
        words.add("听话水");
        words.add("乖乖水");
        words.add("催情香水");
        words.add("迷幻药");
        words.add("GPS定位");
        words.add("窃听器");
        words.add("针孔摄像头");
        words.add("偷拍");
        words.add("跟踪器");
        words.add("微型摄像机");
        words.add("身份证生成器");
        words.add("假证");
        words.add("办证");
        words.add("代开发票");
        words.add("假发票");
        words.add("增值税发票");
        words.add("色情片");
        words.add("黄色片");
        words.add("成人片");
        words.add("AV女优");
        words.add("色情网站");
        words.add("赌博网站");
        words.add("赌钱");
        words.add("赢钱");
        words.add("送彩金");
        words.add("开户送");
        words.add("首充");
        words.add("充值");
        words.add("提现");
        words.add("佣金");
        words.add("日赚");
        words.add("月入");
        words.add("年薪");
        words.add("高富帅");
        words.add("白富美");
        words.add("高回报");
        words.add("稳赚");
        words.add("包赚");
        words.add("内幕消息");
        words.add("庄家");
        words.add("老鼠仓");
        words.add("代孕");
        words.add("试管婴儿");
        words.add("卖卵");
        words.add("卖肾");
        words.add("人体器官");
        words.add("移植");
        words.add("买肾");
        words.add("卖肾");
        words.add("拐卖");
        words.add("人口贩卖");
        words.add("买卖人口");
        words.add("童星");
        words.add("童模");
        words.add("童妻");
        words.add("买童");
        words.add("拐童");
        words.add("小学生");
        words.add("初中生");
        words.add("高中生");
        words.add("处男");
        words.add("处女");
        words.add("约炮");
        words.add("一夜情");
        words.add("援交");
        words.add("找小姐");
        words.add("按摩");
        words.add("大保健");
        words.add("丝袜");
        words.add("制服");
        words.add("学生妹");
        words.add("空姐");
        words.add("护士");
        words.add("教师");
        words.add("人妻");
        words.add("熟女");
        words.add("少妇");
        words.add("萝莉");
        words.add("正太");
        words.add("兽交");
        words.add("人兽");
        words.add("肛交");
        words.add("口交");
        words.add("颜射");
        words.add("内射");
        words.add("潮吹");
        words.add("射精");
        words.add("自慰");
        words.add("手淫");
        words.add("性爱");
        words.add("做爱");
        words.add("性交");
        words.add("群交");
        words.add("换妻");
        words.add("swinger");
        words.add("换偶");
        words.add("多p");
        words.add("3p");
        words.add("4p");
        words.add("乱伦");
        words.add("近亲");
        words.add("乱交");
        words.add("肛交");
        words.add("足交");
        words.add("颜射");
        words.add("紫薇");
        words.add("自慰");
        words.add("飞机");
        words.add("打飞机");
        words.add("手活");
        words.add("口活");
        words.add("乳交");
        words.add("爆乳");
        words.add("巨乳");
        words.add("美乳");
        words.add("美尻");
        words.add("肥臀");
        words.add("大屁股");
        words.add("白虎");
        words.add("青龙");
        words.add("黑木耳");
        words.add("粉木耳");
        words.add("黑逼");
        words.add("骚逼");
        words.add("骚货");
        words.add("贱人");
        words.add("婊子");
        words.add("贱货");
        words.add("破鞋");
        words.add("骚货");
        words.add("荡妇");
        words.add("妓女");
        words.add("小姐");
        words.add("技师");
        words.add("技师");

        sensitiveWords.addAll(words);
    }

    public FilterResult filter(String content) {
        FilterResult result = new FilterResult();
        result.setOriginalContent(content);
        result.setHasSensitiveWord(false);
        result.setSensitiveWords(new ArrayList<>());
        result.setFilteredContent(content);

        if (content == null || content.isEmpty()) {
            return result;
        }

        String filtered = content;

        for (String word : sensitiveWords) {
            if (filtered.contains(word)) {
                result.setHasSensitiveWord(true);
                result.getSensitiveWords().add(word);
                filtered = filtered.replace(word, "***");
            }
        }

        for (String word : customSensitiveWords) {
            if (filtered.contains(word)) {
                result.setHasSensitiveWord(true);
                result.getSensitiveWords().add(word);
                filtered = filtered.replace(word, "***");
            }
        }

        filtered = EMAIL_PATTERN.matcher(filtered).replaceAll("***");
        filtered = PHONE_PATTERN.matcher(filtered).replaceAll("***");
        filtered = URL_PATTERN.matcher(filtered).replaceAll("***");

        result.setFilteredContent(filtered);
        result.setSensitiveWordCount(result.getSensitiveWords().size());

        return result;
    }

    public boolean containsSensitiveWord(String content) {
        if (content == null || content.isEmpty()) {
            return false;
        }

        for (String word : sensitiveWords) {
            if (content.contains(word)) {
                return true;
            }
        }

        for (String word : customSensitiveWords) {
            if (content.contains(word)) {
                return true;
            }
        }

        return EMAIL_PATTERN.matcher(content).find()
            || PHONE_PATTERN.matcher(content).find();
    }

    public void addSensitiveWord(String word) {
        customSensitiveWords.add(word);
        log.info("添加自定义敏感词: {}", word);
    }

    public void removeSensitiveWord(String word) {
        customSensitiveWords.remove(word);
        log.info("移除自定义敏感词: {}", word);
    }

    public void addSensitiveWords(List<String> words) {
        customSensitiveWords.addAll(words);
        log.info("批量添加 {} 个自定义敏感词", words.size());
    }

    public void clearCustomSensitiveWords() {
        customSensitiveWords.clear();
        log.info("清空所有自定义敏感词");
    }

    public Set<String> getAllSensitiveWords() {
        Set<String> all = new HashSet<>(sensitiveWords);
        all.addAll(customSensitiveWords);
        return all;
    }

    public int getSensitiveWordCount() {
        return sensitiveWords.size() + customSensitiveWords.size();
    }

    public int getDefaultSensitiveWordCount() {
        return sensitiveWords.size();
    }

    public int getCustomSensitiveWordCount() {
        return customSensitiveWords.size();
    }

    @Data
    public static class FilterResult {
        private String originalContent;
        private String filteredContent;
        private boolean hasSensitiveWord;
        private List<String> sensitiveWords;
        private int sensitiveWordCount;
        private long filterTime;
    }
}