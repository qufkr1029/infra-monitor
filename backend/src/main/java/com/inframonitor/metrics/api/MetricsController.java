package com.inframonitor.metrics.api;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.inframonitor.metrics.application.MetricsService;

@RestController
@RequestMapping("/api")
public class MetricsController {
    private final MetricsService service;

    public MetricsController(MetricsService service) {
        this.service = service;
    }

    @PostMapping("/metrics")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@Valid @RequestBody MetricsRequest metrics) {
        service.accept(metrics);
    }

    @GetMapping("/metrics/latest")
    public List<MetricsResponse> latest() {
        return service.findLatestForAllHosts();
    }

    @GetMapping("/metrics/history/{hostId}")
    public List<MetricsResponse> history(@PathVariable String hostId,
                                        @RequestParam(defaultValue = "5") int minutes) {
        if (!List.of(1, 5, 10, 30, 60, 180, 360, 720, 1440).contains(minutes)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minutes must be 1, 5, 10, 30, 60, 180, 360, 720 or 1440");
        }
        return service.findHistory(hostId, minutes);
    }

    @GetMapping("/metrics/latest/{hostId}")
    public MetricsResponse latestForHost(@PathVariable String hostId) {
        return service.findLatestForHost(hostId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No metrics for host"));
    }
}
