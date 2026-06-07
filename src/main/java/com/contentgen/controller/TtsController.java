package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.module.media.tts.TtsService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;

@Slf4j
@RestController
@RequestMapping("/tts")
public class TtsController {

    @Autowired
    @Qualifier("aliyunTtsService")
    private TtsService ttsService;

    @PostMapping("/synthesize")
    public Result<TtsResult> synthesize(@RequestBody SynthesizeRequest req) {
        String audioPath = ttsService.synthesize(
                req.getText(),
                req.getVoice() != null ? req.getVoice() : "zhimiao_emo",
                req.getSpeed() != null ? req.getSpeed() : 1.0,
                req.getVolume() != null ? req.getVolume() : 50);
        if (audioPath == null) return Result.error("合成失败，请检查 TTS 配置");

        File file = new File(audioPath);
        TtsResult r = new TtsResult();
        r.setSuccess(true);
        r.setAudioPath(audioPath);
        r.setAudioUrl("/api/tts/audio?path=" + audioPath);
        r.setFileSizeBytes(file.length());
        r.setProvider(file.length() > 1000 ? "ALIYUN" : "MOCK");
        r.setDurationMs(estimateDuration(req.getText()));
        return Result.success(r, "合成成功");
    }

    @GetMapping("/voices")
    public Result<java.util.Map<String, String>> voices() {
        return Result.success(ttsService.getSupportedVoices(), "获取成功");
    }

    @GetMapping("/audio")
    public ResponseEntity<Resource> downloadAudio(@RequestParam String path) {
        File file = new File(path);
        if (!file.exists()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("audio/wav"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"tts_" + file.getName() + "\"")
                .body(new FileSystemResource(file));
    }

    private int estimateDuration(String text) {
        if (text == null) return 1000;
        int cn = 0;
        for (char c : text.toCharArray()) if (c >= 0x4E00 && c <= 0x9FFF) cn++;
        return (int) ((cn / 4.0) * 1000);
    }

    @Data
    public static class SynthesizeRequest {
        private String text;
        private String voice;
        private Double speed;
        private Integer volume;
        private Long contentId;
    }

    @Data
    public static class TtsResult {
        private boolean success;
        private String audioPath;
        private String audioUrl;
        private Long fileSizeBytes;
        private Integer durationMs;
        private String provider;
    }
}
