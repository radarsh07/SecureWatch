package com.securewatch.audit;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    List<AuditLog> findByIdGreaterThanOrderByIdAsc(long id, Pageable page);

    List<AuditLog> findByTargetTypeAndTargetIdOrderByIdAsc(String targetType, String targetId);

    long countByActionAndIpAddressAndCreatedAtAfter(AuditAction action, String ipAddress, Instant after);

    long countByActionAndIpAddressAndActorAndCreatedAtAfter(
            AuditAction action, String ipAddress, String actor, Instant after);

    @Query("""
            select max(a.createdAt) from AuditLog a
            where a.action = com.securewatch.audit.AuditAction.LOGIN_SUCCESS
              and a.ipAddress = :ip and a.actor = :actor""")
    Instant lastSuccessfulLogin(String ip, String actor);
}
