package com.samayahr.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.samayahr.entity.AttendanceLocationUpdate;

public interface AttendanceLocationUpdateRepository extends JpaRepository<AttendanceLocationUpdate, Long> {
    Optional<AttendanceLocationUpdate> findTopBySessionIdOrderByRecordedAtDesc(Long sessionId);
    long deleteByTenantCodeAndRecordedAtBefore(String tenantCode, LocalDateTime before);
}
