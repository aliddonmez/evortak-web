package com.evortak.web;

import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public Map<String, String> health(HttpServletResponse response,
                                      @Value("${RENDER_GIT_COMMIT:}") String commit) {
        if (!commit.isBlank()) response.setHeader("X-Deploy-Commit", commit);
        return Map.of("status", "UP");
    }
}
