package com.instakill.api.rest;

import com.instakill.infrastructure.security.JwtUserPrincipal;
import com.instakill.post.application.AnalyticsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsRestController {

    private final AnalyticsService analyticsService;

    public AnalyticsRestController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/me")
    public AnalyticsResponse getMyAnalytics(@AuthenticationPrincipal JwtUserPrincipal principal) {
        return analyticsService.getUserAnalytics(principal.id());
    }
}