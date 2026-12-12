package com.librasphere.repository;

import com.librasphere.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:search IS NULL OR LOWER(a.actorUsername) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(a.action) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(a.entityType) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(a.details) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:entityType IS NULL OR a.entityType = :entityType)
            """)
    Page<AuditLog> searchLogs(@Param("search") String search,
                              @Param("entityType") String entityType,
                              Pageable pageable);
}
