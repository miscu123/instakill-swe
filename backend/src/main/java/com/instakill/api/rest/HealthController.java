package com.instakill.api.rest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final String instanceName;

    public HealthController(@Value("${instakill.instance-name}") String instanceName) {
        this.instanceName = instanceName;
    }

    /** Includes the instance name so a load balancer test shows which backend answered. */
    @GetMapping
    public Map<String, Object> health() {
        return Map.of("status", "UP", "hostname", instanceName);
    }
}
