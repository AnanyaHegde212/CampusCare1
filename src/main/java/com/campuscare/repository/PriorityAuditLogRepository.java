package com.campuscare.repository;

import com.campuscare.model.PriorityAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PriorityAuditLogRepository extends JpaRepository<PriorityAuditLog, Long> {
    List<PriorityAuditLog> findByGrievanceIdOrderByChangedAtDesc(Long grievanceId);
}
