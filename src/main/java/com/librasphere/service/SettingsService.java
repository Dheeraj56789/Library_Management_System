package com.librasphere.service;

import com.librasphere.dto.SettingDtos;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.LibrarySetting;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.LibrarySettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class SettingsService {

    private final LibrarySettingRepository settingRepository;
    private final EntityMapper mapper;
    private final AuditLogService auditLogService;

    public SettingsService(LibrarySettingRepository settingRepository,
                           EntityMapper mapper,
                           AuditLogService auditLogService) {
        this.settingRepository = settingRepository;
        this.mapper = mapper;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<SettingDtos.LibrarySettingDto> getAllSettings() {
        return settingRepository.findAll().stream()
                .map(mapper::toSettingDto)
                .toList();
    }

    @Transactional
    public SettingDtos.LibrarySettingDto updateSetting(String key, String rawValue, AppUser actor) {
        LibrarySetting setting = settingRepository.findBySettingKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Setting not found: " + key));
        String value = rawValue.trim();
        validateTypedValue(setting.getValueType(), value);
        String oldValue = setting.getSettingValue();
        setting.setSettingValue(value);
        setting.setUpdatedByUser(actor);
        LibrarySetting saved = settingRepository.save(setting);
        auditLogService.log(actor, "UPDATE_SETTING", "LIBRARY_SETTING", saved.getId(),
                "Updated setting '" + key + "' from '" + oldValue + "' to '" + value + "'");
        return mapper.toSettingDto(saved);
    }

    @Transactional(readOnly = true)
    public int getInt(String key, int fallback) {
        return settingRepository.findBySettingKey(key)
                .map(s -> {
                    try {
                        return Integer.parseInt(s.getSettingValue());
                    } catch (NumberFormatException e) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    @Transactional(readOnly = true)
    public BigDecimal getBigDecimal(String key, BigDecimal fallback) {
        return settingRepository.findBySettingKey(key)
                .map(s -> {
                    try {
                        return new BigDecimal(s.getSettingValue());
                    } catch (NumberFormatException e) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    @Transactional(readOnly = true)
    public String getString(String key, String fallback) {
        return settingRepository.findBySettingKey(key)
                .map(LibrarySetting::getSettingValue)
                .orElse(fallback);
    }

    private void validateTypedValue(String valueType, String value) {
        if ("INTEGER".equalsIgnoreCase(valueType)) {
            try {
                int parsed = Integer.parseInt(value);
                if (parsed < 0) {
                    throw new BusinessRuleException("Value must be a non-negative integer.");
                }
            } catch (NumberFormatException e) {
                throw new BusinessRuleException("Value must be a valid integer.");
            }
        } else if ("DECIMAL".equalsIgnoreCase(valueType)) {
            try {
                BigDecimal parsed = new BigDecimal(value);
                if (parsed.compareTo(BigDecimal.ZERO) < 0) {
                    throw new BusinessRuleException("Monetary or decimal value cannot be negative.");
                }
            } catch (NumberFormatException e) {
                throw new BusinessRuleException("Value must be a valid decimal number.");
            }
        }
    }
}
