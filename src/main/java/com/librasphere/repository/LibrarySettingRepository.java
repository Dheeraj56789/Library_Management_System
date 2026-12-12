package com.librasphere.repository;

import com.librasphere.entity.LibrarySetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LibrarySettingRepository extends JpaRepository<LibrarySetting, Long> {
    Optional<LibrarySetting> findBySettingKey(String settingKey);
}
