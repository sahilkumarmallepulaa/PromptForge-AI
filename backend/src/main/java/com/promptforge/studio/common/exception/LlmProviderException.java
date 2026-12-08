package com.promptforge.studio.common.exception;

import org.springframework.http.HttpStatusCode;

public class LlmProviderException extends RuntimeException {

    private final HttpStatusCode statusCode;
    private final String provider;

    public LlmProviderException(HttpStatusCode statusCode, String provider, String message) {
        super(message);
        this.statusCode = statusCode;
        this.provider = provider;
    }

    public HttpStatusCode getStatusCode() {
        return statusCode;
    }

    public String getProvider() {
        return provider;
    }
}
