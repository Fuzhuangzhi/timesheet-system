package com.timesheet.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {
    @GetMapping("/up")
    public Map<String, Object> up() {
        return Map.of("status", "ok", "service", "timesheet-backend");
    }
}
