package com.campuscare.repository;

import com.campuscare.model.Department;
import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceStatus;
import com.campuscare.model.GrievanceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface GrievanceRepository extends JpaRepository<Grievance, Long> {

    List<Grievance> findBySubmittedBy(String submittedBy);

    List<Grievance> findByDepartment(Department department);

    List<Grievance> findByDepartmentAndGrievanceTypeNot(Department department, GrievanceType grievanceType);

    List<Grievance> findByGrievanceType(GrievanceType grievanceType);

    List<Grievance> findByGrievanceTypeAndAcademicDepartmentIgnoreCase(
            GrievanceType grievanceType, String academicDepartment);

    List<Grievance> findByGrievanceTypeAndReviewerOnlyFalse(GrievanceType grievanceType);

    List<Grievance> findByGrievanceTypeNot(GrievanceType grievanceType);

    List<Grievance> findBySubmittedByAndGrievanceType(String submittedBy, GrievanceType grievanceType);

    long countBySubmittedByAndGrievanceTypeAndStatus(String submittedBy, GrievanceType grievanceType, GrievanceStatus status);

    long countBySubmittedByAndGrievanceTypeAndStatusIn(String submittedBy, GrievanceType grievanceType, List<GrievanceStatus> statuses);

    List<Grievance> findByAssignedDepartment(String assignedDepartment);

    List<Grievance> findByAssignedDepartmentAndGrievanceType(String assignedDepartment, GrievanceType grievanceType);

    long countByAssignedDepartmentAndGrievanceType(String assignedDepartment, GrievanceType grievanceType);

    long countByAssignedDepartmentAndGrievanceTypeAndStatus(String assignedDepartment, GrievanceType grievanceType, GrievanceStatus status);

    long countByAssignedDepartment(String assignedDepartment);

    long countByAssignedDepartmentAndStatus(String assignedDepartment, GrievanceStatus status);

    @Query("SELECT g FROM Grievance g WHERE g.status IN :statuses AND g.slaDeadline < :now AND g.isEscalated = false AND g.priority IS NOT NULL AND g.grievanceType != com.campuscare.model.GrievanceType.ADMINISTRATIVE")
    List<Grievance> findBreachedTickets(
            @Param("statuses") List<GrievanceStatus> statuses,
            @Param("now") LocalDateTime now
    );

    List<Grievance> findByStatusInAndSlaDeadlineBeforeAndIsEscalatedFalseAndPriorityIsNotNull(
            List<GrievanceStatus> statuses,
            LocalDateTime deadline
    );
}
