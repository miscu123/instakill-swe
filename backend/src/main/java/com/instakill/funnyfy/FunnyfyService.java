package com.instakill.funnyfy;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.SocketTimeoutException;
import java.util.List;

/**
 * Rewrites post text in a funnier style by calling a local OpenAI-compatible
 * {@code /v1/chat/completions} endpoint (LM Studio).
 */
@Service
public class FunnyfyService {

    private static final Logger log = LoggerFactory.getLogger(FunnyfyService.class);

    private final RestClient restClient;
    private final LocalLlmProperties properties;

    @Autowired
    public FunnyfyService(RestClient.Builder builder, LocalLlmProperties properties) {
        this(builder.clone().requestFactory(requestFactory(properties)).build(), properties);
    }

    FunnyfyService(RestClient restClient, LocalLlmProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    private static SimpleClientHttpRequestFactory requestFactory(LocalLlmProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.connectTimeout());
        factory.setReadTimeout(properties.readTimeout());
        return factory;
    }

    public String makeFunnier(String text) {
        ChatCompletionRequest request = new ChatCompletionRequest(
                properties.model(),
                List.of(new Message("system", properties.systemPrompt()), new Message("user", text)),
                properties.temperature(),
                properties.maxTokens(),
                false
        );

        ChatCompletionResponse response;
        try {
            response = restClient.post()
                    .uri(properties.url())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ChatCompletionResponse.class);
        } catch (ResourceAccessException e) {
            if (e.getCause() instanceof SocketTimeoutException && !isConnectTimeout(e)) {
                log.warn("Local LLM at {} timed out after {}", properties.url(), properties.readTimeout());
                throw new LlmUnavailableException(HttpStatus.GATEWAY_TIMEOUT,
                        "The joke machine took too long to answer. Please try again.", e);
            }
            log.warn("Local LLM at {} is not reachable: {}", properties.url(), e.getMessage());
            throw new LlmUnavailableException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The joke machine is offline. Is the local LLM server running?", e);
        } catch (RestClientResponseException e) {
            log.warn("Local LLM returned HTTP {}: {}", e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new LlmUnavailableException(HttpStatus.BAD_GATEWAY,
                    "The joke machine returned an error (HTTP " + e.getStatusCode().value() + ").", e);
        } catch (RestClientException e) {
            log.warn("Unexpected response from local LLM: {}", e.getMessage());
            throw new LlmUnavailableException(HttpStatus.BAD_GATEWAY,
                    "The joke machine sent back something we couldn't read.", e);
        }

        String content = extractContent(response);
        if (content.isEmpty()) {
            throw new LlmUnavailableException(HttpStatus.BAD_GATEWAY, "The joke machine came back empty-handed.");
        }
        return content;
    }

    private static boolean isConnectTimeout(ResourceAccessException e) {
        String message = e.getCause().getMessage();
        return message != null && message.toLowerCase().contains("connect");
    }

    private static String extractContent(ChatCompletionResponse response) {
        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            return "";
        }
        Message message = response.choices().getFirst().message();
        if (message == null || message.content() == null) {
            return "";
        }
        return cleanUp(message.content());
    }

    /** Small models often wrap the answer in quotes or add surrounding whitespace. */
    static String cleanUp(String content) {
        String text = content.strip();
        if (text.length() >= 2
                && ((text.startsWith("\"") && text.endsWith("\""))
                || (text.startsWith("“") && text.endsWith("”")))) {
            text = text.substring(1, text.length() - 1).strip();
        }
        return text;
    }

    // --- OpenAI chat completions wire format (only the fields we use) ---

    record Message(String role, String content) {
    }

    record ChatCompletionRequest(
            String model,
            List<Message> messages,
            double temperature,
            @JsonProperty("max_tokens") int maxTokens,
            boolean stream
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatCompletionResponse(List<Choice> choices) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Message message) {
    }
}
