package com.instakill.funnyfy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class FunnyfyServiceTest {

    private static final String URL = "http://llm.test/v1/chat/completions";

    private final LocalLlmProperties properties = new LocalLlmProperties(
            URL, "google/gemma-3-270m", "Be funny.", 0.7, 256, Duration.ofSeconds(1), Duration.ofSeconds(2));

    private MockRestServiceServer server;
    private FunnyfyService service;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        service = new FunnyfyService(builder.build(), properties);
    }

    @Test
    void sendsOpenAiChatCompletionRequestAndReturnsRewrittenText() {
        server.expect(requestTo(URL))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.model").value("google/gemma-3-270m"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[0].content").value("Be funny."))
                .andExpect(jsonPath("$.messages[1].role").value("user"))
                .andExpect(jsonPath("$.messages[1].content").value("I am at the lab."))
                .andExpect(jsonPath("$.max_tokens").value(256))
                .andExpect(jsonPath("$.stream").value(false))
                .andRespond(withSuccess("""
                        {"id":"chatcmpl-1","object":"chat.completion",
                         "choices":[{"index":0,"message":{"role":"assistant","content":"  I am at the lab, send snacks!  "},
                                     "finish_reason":"stop"}],
                         "usage":{"prompt_tokens":10,"completion_tokens":8,"total_tokens":18}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(service.makeFunnier("I am at the lab.")).isEqualTo("I am at the lab, send snacks!");
        server.verify();
    }

    @Test
    void stripsQuotesAroundTheAnswer() {
        assertThat(FunnyfyService.cleanUp("\"Funny text\"")).isEqualTo("Funny text");
        assertThat(FunnyfyService.cleanUp("“Funny text”\n")).isEqualTo("Funny text");
        assertThat(FunnyfyService.cleanUp("He said \"hi\"")).isEqualTo("He said \"hi\"");
    }

    @Test
    void llmErrorBecomesBadGateway() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> service.makeFunnier("hello"))
                .isInstanceOf(LlmUnavailableException.class)
                .extracting(e -> ((LlmUnavailableException) e).status())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void emptyChoicesBecomeBadGateway() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.makeFunnier("hello"))
                .isInstanceOf(LlmUnavailableException.class)
                .extracting(e -> ((LlmUnavailableException) e).status())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void serverNotRunningBecomesServiceUnavailable() {
        // Nothing listens on port 1, so the connection is refused immediately.
        LocalLlmProperties offline = new LocalLlmProperties(
                "http://127.0.0.1:1/v1/chat/completions", null, null, null, null,
                Duration.ofSeconds(1), Duration.ofSeconds(1));
        FunnyfyService offlineService = new FunnyfyService(RestClient.builder(), offline);

        assertThatThrownBy(() -> offlineService.makeFunnier("hello"))
                .isInstanceOf(LlmUnavailableException.class)
                .extracting(e -> ((LlmUnavailableException) e).status())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }
}
