package com.contentgen.module.media.tts;

import com.contentgen.service.DynamicConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 阿里云智能语音 TTS 服务实现。
 *
 * 对接阿里云语音合成 REST API，将文字转换为自然流畅的配音。
 * 支持多种音色、语速、音量调节。
 *
 * 文档：https://help.aliyun.com/document_detail/84435.html
 *
 * 配置项：
 *   tts.aliyun.app-key   阿里云智能语音 AppKey
 *   tts.aliyun.token      阿里云 Token（可通过 AccessKey 获取）
 *   tts.aliyun.voice      默认音色（如 "zhimiao_emo"）
 *   tts.aliyun.output-dir 音频输出目录
 */
@Slf4j
@Component
public class AliyunTtsService implements TtsService {

    @Autowired
    private DynamicConfigService cfg;

    // ---- 动态配置读取 ----
    private String appKey()         { return cfg.getString("tts.aliyun.app-key", ""); }
    private String accessKeyId()    { return cfg.getString("tts.aliyun.access-key-id", ""); }
    private String accessKeySecret(){ return cfg.getString("tts.aliyun.access-key-secret", ""); }
    private String defaultVoice()   { return cfg.getString("tts.aliyun.voice", "zhimiao_emo"); }
    private String outputDir()      { return cfg.getString("tts.aliyun.output-dir", "/data/tts-output"); }
    private String apiUrl()         { return cfg.getString("tts.aliyun.api-url", "https://nls-gateway.cn-shanghai.aliyuncs.com/rest/v1/tts/async"); }

    private static final int DEFAULT_VOLUME = 50;    // 默认音量（0~100）

    private final AtomicLong requestCounter = new AtomicLong(0);
    private final AtomicLong failCounter = new AtomicLong(0);
    private final Map<String, String> voiceMap = new LinkedHashMap<>();

    @PostConstruct
    public void init() {
        File dir = new File(outputDir());
        if (!dir.exists()) dir.mkdirs();

        // 注册常见音色
        voiceMap.put("zhimiao_emo", "知妙（情感女声）");
        voiceMap.put("xiaoyun", "小云（标准女声）");
        voiceMap.put("xiaogang", "小刚（标准男声）");
        voiceMap.put("ruoxi", "若兮（温柔女声）");
        voiceMap.put("siqi", "思琪（儿童女声）");
        voiceMap.put("sijia", "思佳（亲和女声）");
        voiceMap.put("aicheng", "艾诚（解说男声）");

        if (validate()) {
            log.info("阿里云TTS服务初始化完成: voice={}, outputDir={}, appKey={}",
                    defaultVoice(), outputDir(), appKey());
        } else {
            log.warn("阿里云TTS配置不完整，将使用离线模拟模式。配置 app-key 和 token 以启用真实语音合成");
        }
    }

    @Override
    public String synthesize(String text, String voice, double speed, int volume) {
        if (text == null || text.isEmpty()) return null;

        String voiceName = (voice != null && !voice.isEmpty()) ? voice : defaultVoice();
        String fileName = "tts_" + System.currentTimeMillis() + "_" + requestCounter.incrementAndGet() + ".wav";
        String outputPath = outputDir() + File.separator + fileName;

        try {
            // Step 1: 尝试真实 TTS API
            if (validate()) {
                boolean success = callAliyunTtsApi(text, voiceName, speedToRate(speed), volume, outputPath);
                if (success) {
                    log.info("TTS合成成功: text='{}' ({}字), voice={}, output={}",
                            truncate(text, 30), text.length(), voiceName, outputPath);
                    return outputPath;
                }
            }

            // Step 2: 离线模拟模式（生成静音音频，保持流水线可用）
            log.warn("使用离线模拟TTS（配置不完整），生成占位音频: {}", outputPath);
            generateSilentWav(outputPath, estimateDuration(text));

        } catch (Exception e) {
            failCounter.incrementAndGet();
            log.error("TTS合成失败: {}", e.getMessage());
        }

        return null;
    }

    @Override
    public String synthesize(String text) {
        return synthesize(text, defaultVoice(), 1.0, DEFAULT_VOLUME);
    }

    @Override
    public SynthesizeBatchResult synthesizeBatch(String[] sentences) {
        SynthesizeBatchResult result = new SynthesizeBatchResult();
        result.setSentences(sentences);
        long startTime = System.currentTimeMillis();

        if (sentences == null || sentences.length == 0) {
            result.setSuccess(true);
            result.setAudioPaths(new String[0]);
            return result;
        }

        List<String> audioPaths = new ArrayList<>();
        for (String sentence : sentences) {
            String path = synthesize(sentence);
            if (path != null) {
                audioPaths.add(path);
            }
        }

        result.setAudioPaths(audioPaths.toArray(new String[0]));
        result.setSuccess(true);
        result.setDurationMs(System.currentTimeMillis() - startTime);

        log.info("批量TTS合成完成: {} 句, 耗时 {}ms", sentences.length, result.getDurationMs());
        return result;
    }

    @Override
    public Map<String, String> getSupportedVoices() {
        return Collections.unmodifiableMap(voiceMap);
    }

    @Override
    public boolean validate() {
        String k = appKey();
        return k != null && !k.isEmpty()
                && !k.equals("your-app-key");
    }

    /**
     * 调用阿里云智能语音 REST API。
     */
    private boolean callAliyunTtsApi(String text, String voice, int rate, int volume, String outputPath) throws Exception {
        // 构造请求参数
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("appkey", appKey());
        params.put("text", text);
        params.put("format", "wav");
        params.put("sample_rate", 16000);
        params.put("voice", voice);
        params.put("volume", volume);
        params.put("speech_rate", rate);
        params.put("enable_subtitle", false);

        // 构造 JSON 请求体
        StringBuilder jsonBody = new StringBuilder();
        jsonBody.append("{");
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            jsonBody.append("\"").append(entry.getKey()).append("\":");
            if (entry.getValue() instanceof String) {
                jsonBody.append("\"").append(escapeJson((String) entry.getValue())).append("\"");
            } else {
                jsonBody.append(entry.getValue());
            }
            jsonBody.append(",");
        }
        if (jsonBody.charAt(jsonBody.length() - 1) == ',') {
            jsonBody.setLength(jsonBody.length() - 1);
        }
        jsonBody.append("}");

        URL url = new URL(apiUrl());
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(60000);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.toString().getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        int code = conn.getResponseCode();
        if (code == 200) {
            // 读取音频数据并保存
            try (java.io.InputStream is = conn.getInputStream();
                 FileOutputStream fos = new FileOutputStream(outputPath)) {
                byte[] buffer = new byte[8192];
                int len;
                while ((len = is.read(buffer)) != -1) {
                    fos.write(buffer, 0, len);
                }
            }
            return true;
        } else {
            log.warn("阿里云TTS API返回非200: code={}", code);
            return false;
        }
    }

    /**
     * 生成占位静音 WAV 文件（用于离线模式 / API 失败时保持流水线运行）。
     */
    private void generateSilentWav(String filePath, int durationMs) throws Exception {
        int sampleRate = 16000;
        int bitsPerSample = 16;
        int numChannels = 1;
        int numSamples = sampleRate * durationMs / 1000;

        // WAV header
        byte[] header = new byte[44];
        int dataSize = numSamples * numChannels * (bitsPerSample / 8);

        header[0] = 'R'; header[1] = 'I'; header[2] = 'F'; header[3] = 'F';
        writeInt(header, 4, 36 + dataSize);
        header[8] = 'W'; header[9] = 'A'; header[10] = 'V'; header[11] = 'E';
        header[12] = 'f'; header[13] = 'm'; header[14] = 't'; header[15] = ' ';
        writeInt(header, 16, 16); // sub chunk size
        writeShort(header, 20, (short) 1); // PCM
        writeShort(header, 22, (short) numChannels);
        writeInt(header, 24, sampleRate);
        writeInt(header, 28, sampleRate * numChannels * (bitsPerSample / 8));
        writeShort(header, 32, (short) (numChannels * (bitsPerSample / 8)));
        writeShort(header, 34, (short) bitsPerSample);
        header[36] = 'd'; header[37] = 'a'; header[38] = 't'; header[39] = 'a';
        writeInt(header, 40, dataSize);

        try (FileOutputStream fos = new FileOutputStream(filePath)) {
            fos.write(header);
            // 写入静音数据（全零）
            byte[] silence = new byte[4096];
            int remaining = dataSize;
            while (remaining > 0) {
                int toWrite = Math.min(remaining, silence.length);
                fos.write(silence, 0, toWrite);
                remaining -= toWrite;
            }
        }
    }

    private void writeInt(byte[] buf, int offset, int value) {
        buf[offset] = (byte) (value & 0xFF);
        buf[offset + 1] = (byte) ((value >> 8) & 0xFF);
        buf[offset + 2] = (byte) ((value >> 16) & 0xFF);
        buf[offset + 3] = (byte) ((value >> 24) & 0xFF);
    }

    private void writeShort(byte[] buf, int offset, short value) {
        buf[offset] = (byte) (value & 0xFF);
        buf[offset + 1] = (byte) ((value >> 8) & 0xFF);
    }

    /** 语速转换：double (0.5~2.0) -> 阿里云 rate (-500~500) */
    private int speedToRate(double speed) {
        if (speed <= 0) return 0;
        return (int) Math.round((speed - 1.0) * 500);
    }

    /** 根据文本长度估算朗读时长（毫秒） */
    private int estimateDuration(String text) {
        if (text == null) return 1000;
        // 中文约 4字/秒，英文约 3词/秒
        int chineseChars = 0;
        for (char c : text.toCharArray()) {
            if (c >= 0x4E00 && c <= 0x9FFF) chineseChars++;
        }
        int otherChars = text.length() - chineseChars;
        int durationMs = (int) ((chineseChars / 4.0 + otherChars / 12.0) * 1000);
        return Math.max(durationMs, 1000);
    }

    private String escapeJson(String s) {
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) + "..." : s;
    }

}
