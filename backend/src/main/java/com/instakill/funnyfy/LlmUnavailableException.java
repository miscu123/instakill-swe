package com.instakill.funnyfy;

import org.springframework.http.HttpStatus;

/**
 * The local LLM could not produce a rewrite: server not running, timed out,
 * or returned an error / unusable response. Carries the HTTP status to return.
 */
public class LlmUnavailableException extends RuntimeException {

    private final HttpStatus status;

    public LlmUnavailableException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public LlmUnavailableException(HttpStatus status, String message) {
        this(status, message, null);
    }

    public HttpStatus status() {
        return status;
    }
}
