package com.contentgen.module.aigener.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
public class ModelRouter {

    public enum ModelType {
        DEEPSEEK,
        TENCENT,
        DOUBAO,
        BAIDU
    }

    public enum TaskPriority {
        HIGH,
        MEDIUM,
        LOW
    }

    @Autowired
    private DeepSeekAdapter deepSeekAdapter;

    @Autowired
    private TencentAdapter tencentAdapter;

    @Autowired
    private DoubaoAdapter doubaoAdapter;

    @Autowired
    private BaiduAdapter baiduAdapter;

    private final Map<ModelType, AiGateway> gatewayMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        registerGateway(ModelType.DEEPSEEK, deepSeekAdapter);
        registerGateway(ModelType.TENCENT, tencentAdapter);
        registerGateway(ModelType.DOUBAO, doubaoAdapter);
        registerGateway(ModelType.BAIDU, baiduAdapter);
        log.info("模型路由初始化完成，已注册 {} 个AI网关", gatewayMap.size());
    }

    public void registerGateway(ModelType type, AiGateway gateway) {
        gatewayMap.put(type, gateway);
        log.info("注册 AI 网关: {} -> {}", type, gateway.getClass().getSimpleName());
    }

    public String route(String prompt, Map<String, Object> params) {
        ModelType modelType = selectModel(params);
        AiGateway gateway = gatewayMap.get(modelType);

        if (gateway == null) {
            log.warn("未找到模型 {} 对应的网关，使用默认 DeepSeek", modelType);
            gateway = deepSeekAdapter;
        }

        log.info("路由到模型: {}, 网关: {}", modelType, gateway.getClass().getSimpleName());
        return gateway.generate(prompt, params);
    }

    public ModelType selectModel(Map<String, Object> params) {
        TaskPriority priority = (TaskPriority) params.getOrDefault("priority", TaskPriority.MEDIUM);
        String taskType = (String) params.getOrDefault("taskType", "general");

        switch (priority) {
            case HIGH:
                return ModelType.DEEPSEEK;
            case LOW:
                return ModelType.DOUBAO;
            case MEDIUM:
            default:
                if ("垂直领域".equals(taskType)) {
                    return ModelType.BAIDU;
                } else if ("娱乐".equals(taskType)) {
                    return ModelType.TENCENT;
                }
                return ModelType.DEEPSEEK;
        }
    }

    public String getModelInfo(ModelType type) {
        AiGateway gateway = gatewayMap.get(type);
        if (gateway instanceof DeepSeekAdapter) {
            DeepSeekAdapter adapter = (DeepSeekAdapter) gateway;
            return String.format("模型: %s, Temperature: %.2f, MaxTokens: %d",
                adapter.getModelName(), adapter.getTemperature(), adapter.getMaxTokens());
        }
        return "未知模型";
    }

    public boolean validateAllGateways() {
        boolean allValid = true;
        for (Map.Entry<ModelType, AiGateway> entry : gatewayMap.entrySet()) {
            if (!entry.getValue().validate()) {
                log.warn("模型 {} 验证失败", entry.getKey());
                allValid = false;
            }
        }
        return allValid;
    }
}