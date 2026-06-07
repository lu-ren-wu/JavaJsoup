package com.contentgen.module.media.video;

import com.contentgen.service.DynamicConfigService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 视频生成器 —— 支持字幕叠加、TTS 配音、背景音乐。
 *
 * 对应 README：
 * "利用 FFmpeg 库，将文章拆分为金句，配合自动匹配的图片轮播，
 *  加上 TTS 生成的配音和背景音乐，自动合成 15-30 秒的短视频。"
 *
 * 增强功能：
 * 1. 字幕叠加（drawtext 滤镜）
 * 2. TTS 配音集成
 * 3. 背景音乐混音
 * 4. 金句拆分
 */
@Slf4j
@Component
public class VideoGenerator {

    @Autowired
    private DynamicConfigService cfg;

    // ---- 动态配置读取 ----
    private String ffmpegPath()       { return cfg.getString("media.video.ffmpeg-path", "/usr/local/bin/ffmpeg"); }
    private String outputDir()        { return cfg.getString("media.video.output-dir", "/data/video-output"); }
    private int    defaultDuration()  { return cfg.getInt("media.video.default-duration", 20); }
    private String defaultBgmPath()   { return cfg.getString("media.video.bgm-path", ""); }
    private String fontPath()         { return cfg.getString("media.video.font-path", "/usr/share/fonts/truetype/wqy/wqy-microhei.ttc"); }

    // ============================================================
    //  核心 API
    // ============================================================

    /**
     * 生成完整短视频（含字幕、配音、背景音乐）。
     *
     * @param title        视频标题
     * @param imagePaths   图片路径列表
     * @param sentences    金句列表（每句对应一帧字幕）
     * @param ttsAudioPath TTS 配音音频路径（可选）
     * @return 生成结果
     */
    public VideoResult generateVideo(String title, List<String> imagePaths,
                                      List<String> sentences, String ttsAudioPath) {
        return generateEnhancedVideo(title, imagePaths, sentences, ttsAudioPath, null);
    }

    /**
     * 生成增强短视频（带背景音乐）。
     *
     * @param title        视频标题
     * @param imagePaths   图片路径列表
     * @param sentences    金句列表（用于字幕）
     * @param ttsAudioPath TTS 配音路径
     * @param bgmPath      背景音乐路径（可选，null 则使用默认）
     * @return 生成结果
     */
    public VideoResult generateEnhancedVideo(String title, List<String> imagePaths,
                                              List<String> sentences, String ttsAudioPath,
                                              String bgmPath) {
        VideoResult result = new VideoResult();
        result.setTitle(title);

        if (imagePaths == null || imagePaths.isEmpty()) {
            result.setSuccess(false);
            result.setError("至少需要一张图片");
            return result;
        }

        File outputDirFile = new File(outputDir());
        if (!outputDirFile.exists()) {
            outputDirFile.mkdirs();
        }

        String outputFileName = UUID.randomUUID().toString() + ".mp4";
        String outputPath = outputDir() + File.separator + outputFileName;
        result.setOutputPath(outputPath);

        try {
            String actualBgm = (bgmPath != null) ? bgmPath : defaultBgmPath();
            String actualTts = ttsAudioPath;

            ProcessBuilder processBuilder = new ProcessBuilder();
            List<String> command = buildEnhancedFfmpegCommand(
                    imagePaths, sentences, actualTts, actualBgm, outputPath);
            processBuilder.command(command);
            processBuilder.redirectErrorStream(true);

            log.info("执行 FFmpeg 命令: {}", String.join(" ", command));
            Process process = processBuilder.start();

            int exitCode = process.waitFor();
            if (exitCode == 0) {
                result.setSuccess(true);
                result.setOutputPath(outputPath);
                log.info("视频生成成功: {}, 图片={}张, 金句={}句",
                        outputPath, imagePaths.size(), sentences != null ? sentences.size() : 0);
            } else {
                result.setSuccess(false);
                result.setError("FFmpeg执行失败，退出码: " + exitCode);
                log.error("视频生成失败: {}", result.getError());
            }
        } catch (Exception e) {
            result.setSuccess(false);
            result.setError("视频生成异常: " + e.getMessage());
            log.error("视频生成异常", e);
        }

        return result;
    }

    /**
     * 生成纯幻灯片视频（无字幕/配音）。
     */
    public VideoResult generateSlideshow(List<String> imagePaths, int secondsPerImage) {
        VideoResult result = new VideoResult();
        result.setTitle("幻灯片视频");

        File outputDirFile = new File(outputDir());
        if (!outputDirFile.exists()) outputDirFile.mkdirs();

        String outputFileName = UUID.randomUUID().toString() + ".mp4";
        String outputPath = outputDir() + File.separator + outputFileName;
        result.setOutputPath(outputPath);

        try {
            List<String> command = new ArrayList<>();
            command.add(ffmpegPath());
            for (String imagePath : imagePaths) {
                command.add("-loop"); command.add("1");
                command.add("-i"); command.add(imagePath);
            }

            StringBuilder filterComplex = new StringBuilder();
            int imageCount = imagePaths.size();
            for (int i = 0; i < imageCount; i++) {
                if (i > 0) filterComplex.append(";");
                filterComplex.append("[").append(i).append(":0]scale=1280:720,fade=t=out:st=")
                        .append((i + 1) * secondsPerImage - 0.5).append(":d=0.5[s").append(i).append("]");
            }

            filterComplex.append(";[s0]");
            for (int i = 1; i < imageCount; i++) filterComplex.append("[s").append(i).append("]");
            filterComplex.append("concat=n=").append(imageCount).append(":v=1:a=0[outv]");

            command.add("-filter_complex"); command.add(filterComplex.toString());
            command.add("-map"); command.add("[outv]");
            command.add("-c:v"); command.add("libx264");
            command.add("-preset"); command.add("medium");
            command.add("-t"); command.add(String.valueOf(imageCount * secondsPerImage));
            command.add("-y"); command.add(outputPath);

            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process process = pb.start();

            int exitCode = process.waitFor();
            result.setSuccess(exitCode == 0);
            if (!result.isSuccess()) {
                result.setError("FFmpeg退出码: " + exitCode);
            }
        } catch (Exception e) {
            result.setSuccess(false);
            result.setError(e.getMessage());
            log.error("生成幻灯片视频失败", e);
        }

        return result;
    }

    /**
     * 将文章拆分为金句。
     * 按句号、问号、感叹号、分句拆分，返回单句列表。
     */
    public List<String> splitIntoSentences(String text) {
        List<String> sentences = new ArrayList<>();
        if (text == null || text.isEmpty()) return sentences;

        String[] parts = text.split("(?<=[。！？.!?\\n])");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.length() >= 4) {
                sentences.add(trimmed);
            } else if (!sentences.isEmpty()) {
                // 短句拼接到上一句
                int last = sentences.size() - 1;
                sentences.set(last, sentences.get(last) + trimmed);
            }
        }

        // 限制最多 10 个金句
        if (sentences.size() > 10) {
            sentences = sentences.subList(0, 10);
        }

        return sentences;
    }

    // ============================================================
    //  FFmpeg 命令构建
    // ============================================================

    /**
     * 构建增强版 FFmpeg 命令，支持：
     * - 多图轮播
     * - drawtext 字幕叠加（金句逐帧显示）
     * - TTS 配音音频
     * - 背景音乐混音
     */
    private List<String> buildEnhancedFfmpegCommand(List<String> imagePaths,
                                                      List<String> sentences,
                                                      String ttsAudioPath,
                                                      String bgmPath,
                                                      String outputPath) {
        List<String> command = new ArrayList<>();
        command.add(ffmpegPath());

        int imageCount = imagePaths.size();

        // 1. 图片输入
        for (String imgPath : imagePaths) {
            command.add("-loop"); command.add("1");
            command.add("-i"); command.add(imgPath);
        }

        // 2. TTS 音频输入（如果有）
        boolean hasTts = ttsAudioPath != null && new File(ttsAudioPath).exists();
        if (hasTts) {
            command.add("-i"); command.add(ttsAudioPath);
        }

        // 3. 背景音乐输入（如果有）
        boolean hasBgm = bgmPath != null && !bgmPath.isEmpty() && new File(bgmPath).exists();
        if (hasBgm) {
            command.add("-i"); command.add(bgmPath);
        }

        // 4. 构建 filter_complex
        String filterComplex = buildFilterComplex(imageCount, hasTts, hasBgm, sentences);
        command.add("-filter_complex"); command.add(filterComplex);

        // 5. 映射输出
        command.add("-map"); command.add("[outv]");
        if (hasTts) {
            command.add("-map"); command.add("[" + imageCount + ":0]");
        }
        if (hasBgm) {
            command.add("-map"); command.add("[mixed]");
        }

        // 6. 编码参数
        command.add("-c:v"); command.add("libx264");
        command.add("-preset"); command.add("medium");
        command.add("-crf"); command.add("23");
        command.add("-c:a"); command.add("aac");
        command.add("-b:a"); command.add("128k");
        command.add("-shortest");
        command.add("-y");
        command.add(outputPath);

        return command;
    }

    /**
     * 构建 filter_complex 字符串。
     *
     * 功能：
     * 1. 图片缩放 + 淡入淡出 + 拼接
     * 2. drawtext 字幕叠加（金句显示在画面下方）
     * 3. TTS 配音 + 背景音乐混音（如果有）
     */
    private String buildFilterComplex(int imageCount, boolean hasTts, boolean hasBgm,
                                       List<String> sentences) {
        StringBuilder fc = new StringBuilder();
        int imgDuration = Math.max(defaultDuration() / Math.max(imageCount, 1), 3);

        // 1) 逐帧处理：scale + fade + drawtext
        for (int i = 0; i < imageCount; i++) {
            if (i > 0) fc.append(";");

            // 缩放
            fc.append("[").append(i).append(":0]scale=1280:720,setsar=1");

            // 淡入
            fc.append(",fade=t=in:st=0:d=0.5");

            // 淡出
            fc.append(",fade=t=out:st=").append(imgDuration - 0.5).append(":d=0.5");

            // drawtext 字幕（如果对应金句存在）
            String sentence = (sentences != null && i < sentences.size()) ? sentences.get(i) : "";
            if (!sentence.isEmpty()) {
                // 对字幕做转义
                String escaped = escapeFfmpegText(sentence);
                // 限制长度（一屏最多显示 30 个中文字符）
                if (escaped.length() > 30) {
                    escaped = escaped.substring(0, 28) + "...";
                }

                fc.append(",drawtext=")
                        .append("fontfile=").append(fontPath()).append(":")
                        .append("text='").append(escaped).append("':")
                        .append("fontcolor=white:fontsize=28:")
                        .append("x=(w-text_w)/2:y=h-text_h-60:")
                        .append("shadowcolor=black:shadowx=2:shadowy=2:")
                        .append("box=1:boxcolor=black@0.4:boxborderw=10:");
            }

            fc.append("[f").append(i).append("]");
        }

        // 2) 拼接所有视频帧
        fc.append(";");
        fc.append("[f0]");
        for (int i = 1; i < imageCount; i++) {
            fc.append("[f").append(i).append("]");
        }
        fc.append("concat=n=").append(imageCount).append(":v=1:a=0[outv]");

        // 3) 音频混音
        int audioInputOffset = imageCount;

        if (hasTts && hasBgm) {
            // TTS + BGM 混音
            fc.append(";[").append(audioInputOffset).append(":0]").append("[").append(audioInputOffset + 1).append(":0]");
            fc.append("amix=inputs=2:duration=first:dropout_transition=2[mixed]");
        } else if (hasTts) {
            // 仅 TTS
            fc.append(";[").append(audioInputOffset).append(":0]acopy[mixed]");
        } else {
            // 无音频 — 添加静音轨道
            fc.append(";aevalsrc=0:d=").append(defaultDuration()).append("[mixed]");
        }

        return fc.toString();
    }

    /**
     * 转义 FFmpeg drawtext 文本中的特殊字符。
     */
    private String escapeFfmpegText(String text) {
        return text
                .replace("\\", "\\\\")
                .replace("'", "\\\\'")
                .replace(":", "\\\\:")
                .replace("[", "\\\\[")
                .replace("]", "\\\\]")
                .replace(",", "\\\\,")
                .replace("\n", " ")
                .replace("\r", "");
    }

    // ============================================================
    //  内部类
    // ============================================================

    @Data
    public static class VideoResult {
        private String title;
        private String outputPath;
        private boolean success;
        private String error;
        private long generateTime;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getOutputPath() { return outputPath; }
        public void setOutputPath(String outputPath) { this.outputPath = outputPath; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
        public long getGenerateTime() { return generateTime; }
        public void setGenerateTime(long generateTime) { this.generateTime = generateTime; }
    }
}
