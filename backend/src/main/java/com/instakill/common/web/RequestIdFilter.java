package com.instakill.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

@Component
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID = "requestId";

    private static final Logger log = LoggerFactory.getLogger(RequestIdFilter.class);

    private final String instanceName;

    public RequestIdFilter(@Value("${instakill.instance-name}") String instanceName) {
        this.instanceName = instanceName;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String requestId = Optional.ofNullable(request.getHeader("X-Request-Id"))
                .filter(value -> !value.isBlank())
                .orElse(UUID.randomUUID().toString());
        MDC.put(REQUEST_ID, requestId);
        response.addHeader("X-Request-Id", requestId);
        // Lets you see behind a load balancer which instance served the request
        response.addHeader("X-Instance-Name", instanceName);
        try {
            filterChain.doFilter(request, response);
        } finally {
            log.info("[{}] {} {} -> {}", instanceName, request.getMethod(), request.getRequestURI(), response.getStatus());
            MDC.remove(REQUEST_ID);
        }
    }
}
