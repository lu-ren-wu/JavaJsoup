package com.contentgen.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.PrePersist;
import javax.persistence.PreUpdate;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * 动态系统配置。
 * 取代 application.yml 中需要手动录入的字段；
 * 通过 DataInitializer 启动时种入，DynamicConfigService 启动时加载到内存。
 */
@Entity
@Table(name = "tb_system_config")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 配置键，全局唯一。形如 {@code ai.deepseek.api-key} / {@code wechat.enabled}。 */
    @Column(name = "config_key", nullable = false, length = 200, unique = true)
    private String configKey;

    /** 分组：ai / platform / media / topic / publish / quality / contentgen */
    @Column(name = "group_name", nullable = false, length = 50)
    private String groupName;

    /** 配置值，一律以字符串存储；读取时按 valueType 转换。 */
    @Column(name = "value", columnDefinition = "TEXT")
    private String value;

    /** 取值类型：string / int / double / boolean / password */
    @Column(name = "value_type", nullable = false, length = 20)
    private String valueType;

    /** 中文显示名。 */
    @Column(name = "label", nullable = false, length = 100)
    private String label;

    /** 字段说明（鼠标悬停提示）。 */
    @Column(name = "description", length = 500)
    private String description;

    /** "去开通" 按钮跳转链接。 */
    @Column(name = "register_url", length = 500)
    private String registerUrl;

    /** 是否敏感字段（API key 等）。true 时前端用密码输入 + 接口遮蔽。 */
    @Column(name = "is_secret", nullable = false)
    private Boolean isSecret;

    /** 同 group 内的显示顺序。 */
    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    /** 高级配置，默认折叠。 */
    @Column(name = "is_advanced", nullable = false)
    private Boolean isAdvanced;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
        if (valueType == null) valueType = "string";
        if (isSecret == null) isSecret = false;
        if (isAdvanced == null) isAdvanced = false;
        if (sortOrder == null) sortOrder = 0;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
