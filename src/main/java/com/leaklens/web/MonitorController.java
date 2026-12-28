package com.leaklens.web;

import com.leaklens.service.LeakLensService;
import com.leaklens.web.Dtos.AlertView;
import com.leaklens.web.Dtos.ScanRequest;
import com.leaklens.web.Dtos.ScanResponse;
import com.leaklens.web.Dtos.StatsResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Monitor side: scan suspicious text, read alerts and stats. */
@RestController
@RequestMapping("/api")
public class MonitorController {

    private final LeakLensService service;

    public MonitorController(LeakLensService service) {
        this.service = service;
    }

    @PostMapping("/scan")
    public ScanResponse scan(@Valid @RequestBody ScanRequest request) {
        return service.scan(request);
    }

    @GetMapping("/alerts")
    public List<AlertView> alerts(@RequestParam(defaultValue = "50") int limit,
                                  @RequestParam(defaultValue = "0") int offset,
                                  @RequestParam(required = false) String minSeverity) {
        return service.alerts(limit, offset, minSeverity);
    }

    @GetMapping("/stats")
    public StatsResponse stats() {
        return service.stats();
    }
}
