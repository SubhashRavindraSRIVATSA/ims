package com.subhash.ims.controller;

import com.subhash.ims.dto.DashboardStats;
import com.subhash.ims.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public DashboardStats getStats(@RequestParam(defaultValue = "10") int lowStockThreshold) {
        return dashboardService.getStats(lowStockThreshold);
    }
}
