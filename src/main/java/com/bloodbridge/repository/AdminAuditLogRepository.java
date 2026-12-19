package com.bloodbridge.repository;

import com.bloodbridge.entity.AdminAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, UUID> {
    @Query("""
            select entry from AdminAuditLog entry
            where (:action = '' or lower(entry.action) like concat('%', :action, '%'))
              and (:targetType = '' or lower(entry.targetType) = :targetType)
            order by entry.createdAt desc, entry.id desc
            """)
    Page<AdminAuditLog> findAdminPage(
            @Param("action") String action,
            @Param("targetType") String targetType,
            Pageable pageable);

    Optional<AdminAuditLog> findByIdempotencyKey(String idempotencyKey);
}
