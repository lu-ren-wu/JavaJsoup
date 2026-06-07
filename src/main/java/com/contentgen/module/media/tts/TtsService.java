package com.contentgen.module.media.tts;

import java.util.Map;

/**
 * TTS（文字转语音）服务接口。
 *
 * 用于将文章金句转换为配音音频，配合 FFmpeg 合成短视频。
 * 对应 README 中 "TTS（文字转语音，如阿里云智能语音服务）" 的描述。
 */
public interface TtsService {

    /**
     * 将文字转换为语音并保存到本地文件。
     *
     * @param text       要合成的文字
     * @param voice      音色（如 "zhimiao_emo"、"xiaoyun" 等）
     * @param speed      语速（0.5 ~ 2.0）
     * @param volume     音量（0 ~ 100）
     * @return 生成的音频文件路径
     */
    String synthesize(String text, String voice, double speed, int volume);

    /**
     * 使用默认参数合成语音。
     */
    String synthesize(String text);

    /**
     * 批量合成多个句子到不同音频文件。
     *
     * @param sentences 句子列表
     * @return 每个句子对应的音频文件路径列表
     */
    SynthesizeBatchResult synthesizeBatch(String[] sentences);

    /**
     * 获取支持的音色列表。
     */
    Map<String, String> getSupportedVoices();

    /**
     * 验证配置是否有效。
     */
    boolean validate();

    /** TTS 供应商枚举 */
    enum TtsProvider {
        ALIYUN,      // 阿里云智能语音
        AZURE,       // Azure 认知服务
        BAIDU,       // 百度语音合成
        OPENAI       // OpenAI TTS
    }

    class SynthesizeBatchResult {
        private String[] sentences;
        private String[] audioPaths;
        private boolean success;
        private String error;
        private long durationMs;

        public String[] getSentences() { return sentences; }
        public void setSentences(String[] sentences) { this.sentences = sentences; }
        public String[] getAudioPaths() { return audioPaths; }
        public void setAudioPaths(String[] audioPaths) { this.audioPaths = audioPaths; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
        public long getDurationMs() { return durationMs; }
        public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
    }
}
