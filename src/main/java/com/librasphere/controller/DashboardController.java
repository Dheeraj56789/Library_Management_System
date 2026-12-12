package com.librasphere.controller;

import com.librasphere.dto.DashboardDtos;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.DashboardService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboards", description = "Live KPI statistics and activity feeds backed by MySQL queries")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/staff")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public DashboardDtos.DashboardSummaryResponse staffDashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return dashboardService.getStaffDashboard(fromDate, toDate);
    }

    @GetMapping("/member")
    public DashboardDtos.MemberDashboardResponse memberDashboard() {
        return dashboardService.getMemberDashboard(SecurityUtils.requireCurrentUser());
    }
}
