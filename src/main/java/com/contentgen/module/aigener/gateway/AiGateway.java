package com.contentgen.module.aigener.gateway;

import java.util.Map;

public interface AiGateway {

    String generate(String prompt, Map<String, Object> params);

    String generateWithTemplate(String templateName, Map<String, Object> variables);

    boolean validate();
}