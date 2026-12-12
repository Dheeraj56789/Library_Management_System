package com.librasphere.controller;

import com.librasphere.dto.PagedResponse;
import com.librasphere.dto.SettingDtos;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.AuditLogRepository;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.SettingsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Settings & Audit Logs", description = "Configurable library policies and system audit trail")
public class SettingsController {

    private final SettingsService settingsService;
    private final AuditLogRepository auditLogRepository;
    private final EntityMapper mapper;

    public SettingsController(SettingsService settingsService,
                              AuditLogRepository auditLogRepository,
                              EntityMapper mapper) {
        this.settingsService = settingsService;
        this.auditLogRepository = auditLogRepository;
        this.mapper = mapper;
    }

    @GetMapping("/settings")
    @PreAuthorize("hasRole('ADMIN')")
    public List<SettingDtos.LibrarySettingDto> getAllSettings() {
        return settingsService.getAllSettings();
    }

    @PutMapping("/settings/{key}")
    @PreAuthorize("hasRole('ADMIN')")
    public SettingDtos.LibrarySettingDto updateSetting(@PathVariable String key,
                                                       @Valid @RequestBody SettingDtos.UpdateSettingRequest request) {
        return settingsService.updateSetting(key, request.settingValue(), SecurityUtils.requireCurrentUser());
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasRole('ADMIN')")
    public PagedResponse<SettingDtos.AuditLogDto> getAuditLogs(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String entityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        String normalizedEntity = (entityType == null || entityType.isBlank()) ? null : entityType.trim();
        return PagedResponse.from(
                auditLogRepository.searchLogs(normalizedSearch, normalizedEntity,
                                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")))
                        .map(mapper::toAuditLogDto)
        );
    }
}
