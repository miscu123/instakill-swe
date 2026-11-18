package com.instakill.funnyfy;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Connection settings for the local OpenAI-compatible LLM server (e.g. LM Studio).
 * Bound from {@code instakill.llm.*}; the URL and model come from the
 * {@code LOCAL_LLM_URL} / {@code LOCAL_LLM_MODEL} environment variables (see application.yaml).
 */
@ConfigurationProperties(prefix = "instakill.llm")
public record LocalLlmProperties(
        String url,
        String model,
        String systemPrompt,
        Double temperature,
        Integer maxTokens,
        Duration connectTimeout,
        Duration readTimeout
) {
    public LocalLlmProperties {
        if (url == null || url.isBlank()) {
            url = "http://localhost:12345/v1/chat/completions";
        }
        if (model == null || model.isBlank()) {
            model = "google/gemma-3-270m";
        }
        if (systemPrompt == null || systemPrompt.isBlank()) {
            systemPrompt = "Always reply with the user's message, but rewritten in a more funny style.";
        }
        if (temperature == null) {
            temperature = 0.7;
        }
        if (maxTokens == null) {
            maxTokens = 256;
        }
        if (connectTimeout == null) {
            connectTimeout = Duration.ofSeconds(2);
        }
        if (readTimeout == null) {
            readTimeout = Duration.ofSeconds(30);
        }
    }
}
