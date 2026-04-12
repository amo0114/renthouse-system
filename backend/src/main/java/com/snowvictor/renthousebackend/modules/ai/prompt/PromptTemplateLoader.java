package com.snowvictor.renthousebackend.modules.ai.prompt;

import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 从 classpath 加载 Prompt 模板，并做简单缓存。
 */
@Component
public class PromptTemplateLoader {

    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public String load(String path) {
        return cache.computeIfAbsent(path, this::readClasspathResource);
    }

    private String readClasspathResource(String path) {
        try (InputStream input = PromptTemplateLoader.class.getClassLoader().getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalStateException("Prompt template not found: " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load prompt template: " + path, e);
        }
    }
}
