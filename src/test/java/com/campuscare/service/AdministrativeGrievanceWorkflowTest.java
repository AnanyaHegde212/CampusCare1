package com.campuscare.service;

import com.campuscare.model.*;
import com.campuscare.repository.GrievanceRepository;
import com.campuscare.repository.PriorityAuditLogRepository;
import com.campuscare.repository.ResolverRepository;
import com.campuscare.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdministrativeGrievanceWorkflowTest {

    private GrievanceRepository grievanceRepository;
    private PriorityAuditLogRepository priorityAuditLogRepository;
    private UserRepository userRepository;
    private EmailService emailService;
    private NotificationService notificationService;
    private ResolverRepository resolverRepository;
    private FileStorageService fileStorageService;
    private GrievanceService grievanceService;

    @BeforeEach
    void setUp() {
        grievanceRepository = Mockito.mock(GrievanceRepository.class);
        priorityAuditLogRepository = Mockito.mock(PriorityAuditLogRepository.class);
        userRepository = Mockito.mock(UserRepository.class);
        emailService = Mockito.mock(EmailService.class);
        notificationService = Mockito.mock(NotificationService.class);
        resolverRepository = Mockito.mock(ResolverRepository.class);
        fileStorageService = Mockito.mock(FileStorageService.class);

        grievanceService = new GrievanceService(
                grievanceRepository,
                emailService,
                notificationService,
                resolverRepository,
                fileStorageService,
                priorityAuditLogRepository,
                userRepository
        );
    }

    @Test
    void testFileGrievance_NewlySubmittedMustRemainUnassessed() {
        Grievance input = new Grievance();
        input.setTitle("Hostel Water Leakage");
        input.setGrievanceType(GrievanceType.HOSTEL);

        when(grievanceRepository.save(any(Grievance.class))).thenAnswer(inv -> inv.getArgument(0));

        Grievance created = grievanceService.submitGrievance(input, "student1");

        assertNull(created.getPriority(), "Newly submitted grievance must NOT have default MEDIUM priority");
        assertNull(created.getSlaDeadline(), "SLA deadline must remain null until priority is assigned");
        assertTrue(created.isUnassessed(), "Grievance must report isUnassessed() = true");
        assertFalse(created.isOverdue(), "Unassessed grievance must never be marked overdue");
    }

    @Test
    void generalAdministrativeComplaintIsStoredAsOneCommonRecord() {
        Grievance input = new Grievance();
        input.setTitle("General administrative service delay");
        input.setGrievanceType(GrievanceType.ADMINISTRATIVE);
        input.setReviewerOnly(false);
        input.setDepartment(Department.ACADEMICS);
        input.setAcademicDepartment("CSE");

        when(grievanceRepository.save(any(Grievance.class))).thenAnswer(inv -> inv.getArgument(0));

        Grievance created = grievanceService.submitGrievance(input, "student1");

        assertSame(input, created);
        assertEquals("ALL_DEPARTMENTS", created.getAssignedDepartment());
        assertNull(created.getDepartment());
        assertNull(created.getAcademicDepartment());
        assertEquals(GrievanceStatus.PENDING, created.getStatus());
        assertNull(created.getPriority());
        verify(grievanceRepository, times(1)).save(input);
    }

    @Test
    void testAssignOrUpdatePriority_CalculatesSlaFromOriginalCreatedAt() {
        LocalDateTime originalSubmissionTime = LocalDateTime.of(2026, 11, 20, 10, 0);

        Grievance grievance = new Grievance();
        grievance.setId(10L);
        grievance.setTitle("Classroom Projector Malfunction");
        grievance.setGrievanceType(GrievanceType.COLLEGE);
        grievance.setCreatedAt(originalSubmissionTime);
        grievance.setPriority(null);
        grievance.setSlaDeadline(null);

        when(grievanceRepository.findById(10L)).thenReturn(Optional.of(grievance));
        when(grievanceRepository.save(any(Grievance.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Assign HIGH priority (2 days SLA)
        grievanceService.assignOrUpdatePriority(10L, Priority.HIGH, "Critical lab lecture scheduled", "college_admin");

        assertEquals(Priority.HIGH, grievance.getPriority());
        assertEquals(originalSubmissionTime.plusDays(2), grievance.getSlaDeadline());
        assertFalse(grievance.isUnassessed());

        // Verify audit log entry was persisted
        ArgumentCaptor<PriorityAuditLog> logCaptor = ArgumentCaptor.forClass(PriorityAuditLog.class);
        verify(priorityAuditLogRepository).save(logCaptor.capture());
        PriorityAuditLog log = logCaptor.getValue();
        assertEquals(10L, log.getGrievance().getId());
        assertNull(log.getOldPriority());
        assertEquals(Priority.HIGH, log.getNewPriority());
        assertEquals("Critical lab lecture scheduled", log.getReason());
        assertEquals("college_admin", log.getChangedBy());

        // 2. Re-assign to CRITICAL (24 hours SLA from original submission time)
        grievanceService.assignOrUpdatePriority(10L, Priority.CRITICAL, "Exam tomorrow morning", "college_admin");
        assertEquals(Priority.CRITICAL, grievance.getPriority());
        assertEquals(originalSubmissionTime.plusHours(24), grievance.getSlaDeadline());
    }

    @Test
    void testReviewerIsolation_AccusedAdminCannotAccessOrManage() {
        Grievance administrativeGrievance = new Grievance();
        administrativeGrievance.setId(50L);
        administrativeGrievance.setGrievanceType(GrievanceType.ADMINISTRATIVE);
        administrativeGrievance.setAccusedAdminUsername("superadmin");
        administrativeGrievance.setAccusedAdminName("Dr. Sarah Super");

        // Reviewer matching accused username
        assertTrue(grievanceService.isAccused(administrativeGrievance, "superadmin", "Other Name"));
        // Reviewer matching accused full name
        assertTrue(grievanceService.isAccused(administrativeGrievance, "someone_else", "Dr. Sarah Super"));
        // Neutral reviewer
        assertFalse(grievanceService.isAccused(administrativeGrievance, "reviewer1", "Prof. Neutral"));
    }

    @Test
    void testGetAdministrativeGrievancesForReviewer_FiltersOutAccusedComplaints() {
        Grievance complaintAgainstSelf = new Grievance();
        complaintAgainstSelf.setId(101L);
        complaintAgainstSelf.setGrievanceType(GrievanceType.ADMINISTRATIVE);
        complaintAgainstSelf.setAccusedAdminUsername("reviewer1");

        Grievance complaintAgainstOther = new Grievance();
        complaintAgainstOther.setId(102L);
        complaintAgainstOther.setGrievanceType(GrievanceType.ADMINISTRATIVE);
        complaintAgainstOther.setAccusedAdminUsername("dean_academics");
        complaintAgainstOther.setAccusedAdminName("Dean Johnson");

        when(grievanceRepository.findByGrievanceType(GrievanceType.ADMINISTRATIVE))
                .thenReturn(List.of(complaintAgainstSelf, complaintAgainstOther));

        List<Grievance> visibleToReviewer = grievanceService.getAdministrativeGrievancesForReviewer(
                "reviewer1", "Independent Reviewer"
        );

        assertEquals(1, visibleToReviewer.size());
        assertEquals(102L, visibleToReviewer.get(0).getId());
    }

    @Test
    void testUpdateAdministrativeWorkflow_UpdatesStatusAndPrivateInvestigationNotes() {
        Grievance adminGrievance = new Grievance();
        adminGrievance.setId(200L);
        adminGrievance.setGrievanceType(GrievanceType.ADMINISTRATIVE);
        adminGrievance.setStatus(GrievanceStatus.PENDING);

        when(grievanceRepository.findById(200L)).thenReturn(Optional.of(adminGrievance));
        when(grievanceRepository.save(any(Grievance.class))).thenAnswer(inv -> inv.getArgument(0));

        grievanceService.updateAdministrativeWorkflow(
                200L,
                "UNDER_INVESTIGATION",
                "Review board commenced inquiry",
                "Internal witness testimony collected from lab assistants",
                null,
                "reviewer1"
        );

        assertEquals(GrievanceStatus.UNDER_INVESTIGATION, adminGrievance.getStatus());
        assertEquals("Review board commenced inquiry", adminGrievance.getStudentUpdateNotes());
        assertTrue(adminGrievance.getInvestigationNotes().contains("Internal witness testimony collected from lab assistants"));
        assertEquals("reviewer1", adminGrievance.getAssignedReviewer());
    }
}
