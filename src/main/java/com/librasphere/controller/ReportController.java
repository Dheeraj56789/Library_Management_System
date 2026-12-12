package com.librasphere.controller;

import com.librasphere.dto.*;
import com.librasphere.service.ReportService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
@Tag(name = "Reports", description = "Operational reports and CSV exports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/inventory")
    public List<SettingDtos.InventoryReportRow> inventoryReport(@RequestParam(required = false) String search) {
        return reportService.getInventoryReport(search);
    }

    @GetMapping("/circulation")
    public List<DashboardDtos.MonthlyMetricDto> circulationReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return reportService.getMonthlyCirculationReport(fromDate, toDate);
    }

    @GetMapping("/most-borrowed")
    public List<DashboardDtos.TopBookMetricDto> mostBorrowed(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "20") int limit) {
        return reportService.getMostBorrowedBooks(fromDate, toDate, Math.min(limit, 100));
    }

    @GetMapping("/popular-categories")
    public List<DashboardDtos.CategoryMetricDto> popularCategories(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return reportService.getPopularCategories(fromDate, toDate);
    }

    @GetMapping("/active-members")
    public List<SettingDtos.ActiveMemberReportDto> activeMembers(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "20") int limit) {
        return reportService.getMostActiveMembers(fromDate, toDate, Math.min(limit, 100));
    }

    @GetMapping("/overdue")
    public List<CirculationDtos.BookLoanResponse> overdueReport() {
        return reportService.getOverdueReport();
    }

    @GetMapping("/fines")
    public SettingDtos.FineCollectionSummary fineSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return reportService.getFineCollectionSummary(fromDate, toDate);
    }

    @GetMapping("/fine-details")
    public List<FineDtos.FineResponse> fineDetails(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return reportService.getFineDetailsReport(fromDate, toDate);
    }

    @GetMapping("/reservations")
    public List<ReservationDtos.ReservationResponse> reservationReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return reportService.getReservationReport(fromDate, toDate);
    }

    @GetMapping(value = "/export", produces = "text/csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(defaultValue = "inventory") String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search) {
        String csv = reportService.exportCsv(type, fromDate, toDate, search);
        String filename = "librasphere-" + type.toLowerCase().replaceAll("[^a-z0-9_-]", "") + "-report.csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
