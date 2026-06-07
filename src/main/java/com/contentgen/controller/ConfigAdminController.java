package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.dto.ConfigGroupVO;
import com.contentgen.dto.ConfigItemVO;
import com.contentgen.dto.ConfigUpdateRequest;
import com.contentgen.entity.SystemConfig;
import com.contentgen.repository.SystemConfigRepository;
import com.contentgen.service.DynamicConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 系统配置管理 API。
 * <p>提供三个层级的访问控制：
 * <ul>
 *   <li>{@code GET /config}、{@code /config/masked}、{@code /config/group/{name}}：安全（值已 mask）</li>
 *   <li>{@code GET /config/raw/{key}}、{@code PUT /config/{key}}、{@code POST /config/reload}：
 *       <b>特权操作</b>，v1 限制只允许 localhost 访问，避免 API Key 明文泄漏和配置被远程篡改</li>
 * </ul>
 * v2 应替换为 Spring Security + 角色权限（{@code ROLE_ADMIN}）。
 */
@Slf4j
@RestController
@RequestMapping("/config")
public class ConfigAdminController {

    /** 视为本地的地址。 */
    private static final Set<String> LOCALHOST_ADDRS = Set.of(
            "127.0.0.1", "0:0:0:0:0:0:0:1", "::1", "localhost");



    /** UI 上 group -> 中文显示名 的映射（前端也保留一份以防格式漂移）。 */
    private static final Map<String, String> GROUP_LABELS = new LinkedHashMap<>();
    static {
        GROUP_LABELS.put("ai",         "AI 模型服务");
        GROUP_LABELS.put("platform",   "发布平台");
        GROUP_LABELS.put("media",      "媒体处理");
        GROUP_LABELS.put("topic",      "热词数据源");
        GROUP_LABELS.put("publish",    "发布调度（高级）");
        GROUP_LABELS.put("quality",    "内容质量");
        GROUP_LABELS.put("contentgen", "缓存与性能");
    }

    private final SystemConfigRepository repo;
    private final DynamicConfigService dynamicConfigService;

    @Autowired
    public ConfigAdminController(SystemConfigRepository repo,
                                 DynamicConfigService dynamicConfigService) {
        this.repo = repo;
        this.dynamicConfigService = dynamicConfigService;
    }

    /** 全量配置，按 group 排序，secret 字段值遮蔽为 "****"。 */
    @GetMapping
    public Result<List<ConfigGroupVO>> listAll() {
        List<ConfigGroupVO> groups = buildGroups(repo.findAll(), true);
        return Result.success(groups);
    }

    /** 等同 listAll，语义化别名。 */
    @GetMapping("/masked")
    public Result<List<ConfigGroupVO>> listMasked() {
        return listAll();
    }

    /** 拉单个 group。 */
    @GetMapping("/group/{name}")
    public Result<List<ConfigGroupVO>> getGroup(@PathVariable String name) {
        List<SystemConfig> rows = repo.findByGroupNameOrderBySortOrderAsc(name);
        if (rows.isEmpty()) return Result.success(new ArrayList<>());
        List<ConfigGroupVO> groups = buildGroups(rows, true);
        return Result.success(groups);
    }

    /**
     * 管理员自看明文（v1 仅 localhost 可访问，注释提示 v2 加权限校验）。
     * 注意：仅用于 admin 排障，不应暴露给普通用户。
     */
    @GetMapping("/raw/{key}")
    public Result<ConfigItemVO> getRaw(@PathVariable String key, HttpServletRequest req) {
        Result<Void> gate = requireLocalhost(req);
        if (gate != null) return Result.error(403, gate.getMessage());

        String decoded = decode(key);
        Optional<SystemConfig> row = dynamicConfigService.findRow(decoded);
        if (row.isEmpty()) return Result.error(404, "配置不存在: " + decoded);
        return Result.success(toVO(row.get(), false));
    }

    /** 更新单条配置。 */
    @PutMapping("/{key}")
    public Result<ConfigItemVO> update(@PathVariable String key,
                                       @RequestBody ConfigUpdateRequest req,
                                       HttpServletRequest httpReq) {
        Result<Void> gate = requireLocalhost(httpReq);
        if (gate != null) return Result.error(403, gate.getMessage());

        String decoded = decode(key);
        SystemConfig saved = dynamicConfigService.updateAndPersist(decoded, req.getValue());
        return Result.success(toVO(saved, true), "保存成功");
    }

    /** 手动触发重载（兜底用，60s 轮询之外立刻生效）。 */
    @PostMapping("/reload")
    public Result<Void> reload(HttpServletRequest req) {
        Result<Void> gate = requireLocalhost(req);
        if (gate != null) return Result.error(403, gate.getMessage());

        dynamicConfigService.reload();
        return Result.success(null, "已重载");
    }

    // ----------------- 访问控制 -----------------

    /**
     * 检查请求是否来自本地（localhost / 127.0.0.1 / ::1）。
     * <p>支持反向代理：先看 {@code X-Forwarded-For}，再看 {@code X-Real-IP}，最后看 {@code remoteAddr}。
     * @return null 表示通过；非 null 的 Result 表示拒绝（带原因）
     */
    private Result<Void> requireLocalhost(HttpServletRequest req) {
        String clientIp = resolveClientIp(req);
        if (LOCALHOST_ADDRS.contains(clientIp)) {
            return null;
        }
        log.warn("ConfigAdmin 特权操作被拒绝: 远端地址={} 不在白名单内, path={}",
                clientIp, req.getRequestURI());
        return Result.error(403,
                "该接口仅限本地访问（remote=" + clientIp + "）。v2 将改为 Spring Security 角色校验。");
    }

    private static String resolveClientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty()) {
            // 取第一个（最原始的客户端）
            int comma = xff.indexOf(',');
            return (comma > 0 ? xff.substring(0, comma) : xff).trim();
        }
        String xri = req.getHeader("X-Real-IP");
        if (xri != null && !xri.isEmpty()) return xri.trim();
        return req.getRemoteAddr();
    }

    // ----------------- helpers -----------------

    private List<ConfigGroupVO> buildGroups(List<SystemConfig> rows, boolean maskSecrets) {
        Map<String, List<ConfigItemVO>> grouped = rows.stream()
            .sorted((a, b) -> {
                int g = a.getGroupName().compareTo(b.getGroupName());
                if (g != 0) return g;
                int s = Integer.compare(
                    a.getSortOrder() == null ? 0 : a.getSortOrder(),
                    b.getSortOrder() == null ? 0 : b.getSortOrder());
                if (s != 0) return s;
                return a.getConfigKey().compareTo(b.getConfigKey());
            })
            .map(c -> toVO(c, maskSecrets))
            .collect(Collectors.groupingBy(
                ConfigItemVO::getGroup,
                LinkedHashMap::new,
                Collectors.toList()));

        List<ConfigGroupVO> out = new ArrayList<>();
        // 按 GROUP_LABELS 的顺序输出
        for (Map.Entry<String, String> e : GROUP_LABELS.entrySet()) {
            List<ConfigItemVO> items = grouped.remove(e.getKey());
            if (items == null || items.isEmpty()) continue;
            out.add(ConfigGroupVO.builder()
                .group(e.getKey())
                .label(e.getValue())
                .items(items)
                .build());
        }
        // 未在 GROUP_LABELS 声明的 group 兜底输出
        for (Map.Entry<String, List<ConfigItemVO>> e : grouped.entrySet()) {
            out.add(ConfigGroupVO.builder()
                .group(e.getKey())
                .label(e.getKey())
                .items(e.getValue())
                .build());
        }
        return out;
    }

    private ConfigItemVO toVO(SystemConfig c, boolean maskSecrets) {
        String displayValue = c.getValue();
        boolean secret = Boolean.TRUE.equals(c.getIsSecret());
        if (maskSecrets && secret) {
            displayValue = maskValue(displayValue);
        }
        return ConfigItemVO.builder()
            .key(c.getConfigKey())
            .group(c.getGroupName())
            .value(displayValue)
            .valueType(c.getValueType())
            .label(c.getLabel())
            .description(c.getDescription())
            .registerUrl(c.getRegisterUrl())
            .isSecret(secret)
            .sortOrder(c.getSortOrder())
            .isAdvanced(Boolean.TRUE.equals(c.getIsAdvanced()))
            .updatedAt(c.getUpdatedAt())
            .build();
    }

    private String maskValue(String v) {
        if (v == null || v.isEmpty()) return "";
        if (v.length() <= 6) return "****";
        return v.substring(0, 2) + "****" + v.substring(v.length() - 2);
    }

    private String decode(String key) {
        try { return URLDecoder.decode(key, StandardCharsets.UTF_8.name()); }
        catch (Exception e) { return key; }
    }
}
