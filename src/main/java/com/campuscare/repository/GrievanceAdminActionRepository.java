package com.campuscare.repository;

import com.campuscare.model.GrievanceAdminAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GrievanceAdminActionRepository extends JpaRepository<GrievanceAdminAction, Long> {
    List<GrievanceAdminAction> findByGrievanceIdOrderByPerformedAtAsc(Long grievanceId);
}
