package com.campuscare.service;

import com.campuscare.model.*;
import com.campuscare.repository.GrievanceRepository;
import com.campuscare.repository.GrievanceStatusHistoryRepository;
import com.campuscare.repository.PriorityAuditLogRepository;
import com.campuscare.repository.ResolverRepository;
import com.campuscare.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DepartmentAdminScopeTest {

    private GrievanceRepository grievanceRepository;
    private UserRepository userRepository;
    private PriorityAuditLogRepository priorityAuditLogRepository;
    private GrievanceService grievanceService;

    @BeforeEach
    void setUp() {
        grievanceRepository = mock(GrievanceRepository.class);
        userRepository = mock(UserRepository.class);
        priorityAuditLogRepository = mock(PriorityAuditLogRepository.class);
        grievanceService = new GrievanceService(
                grievanceRepository,
                mock(EmailService.class),
                mock(NotificationService.class),
                mock(ResolverRepository.class),
                mock(FileStorageService.class),
                priorityAuditLogRepository,
                userRepository,
                mock(GrievanceStatusHistoryRepository.class));
    }

    @Test
    void cseQueueContainsOnlyCseCollegeRecordsAndTheSharedCanonicalRecord() {
        AppUser cseAdmin = admin("cse-admin", Department.ACADEMICS, AcademicDepartment.CSE);
        Grievance cseTicket = ticket(1L, GrievanceType.COLLEGE);
        cseTicket.setAcademicDepartment("CSE");
        Grievance sharedAdministrative = ticket(2L, GrievanceType.ADMINISTRATIVE);
        sharedAdministrative.setReviewerOnly(false);

        when(grievanceRepository.findByGrievanceTypeAndAcademicDepartmentIgnoreCase(
                GrievanceType.COLLEGE, "CSE")).thenReturn(List.of(cseTicket));
        when(grievanceRepository.findByAssignedDepartmentAndGrievanceType("HOSTEL", GrievanceType.HOSTEL))
                .thenReturn(List.of(ticket(8L, GrievanceType.HOSTEL)));
        when(grievanceRepository.findByGrievanceTypeAndReviewerOnlyFalse(GrievanceType.ADMINISTRATIVE))
                .thenReturn(List.of(sharedAdministrative));

        List<Grievance> queue = grievanceService.getCollegeGrievancesForAdmin(cseAdmin);

        assertEquals(2, queue.size());
        assertSame(cseTicket, queue.get(0));
        assertSame(sharedAdministrative, queue.get(1));
        verify(grievanceRepository).findByGrievanceTypeAndAcademicDepartmentIgnoreCase(
                GrievanceType.COLLEGE, "CSE");

        AppUser hostelAdmin = admin("hostel-admin", Department.HOSTEL, null);
        List<Grievance> hostelQueue = grievanceService.getHostelGrievancesForAdmin(hostelAdmin);
        assertTrue(hostelQueue.stream().anyMatch(item -> item == sharedAdministrative),
                "The same shared administrative entity must be visible in the Hostel queue.");
    }

    @Test
    void infrastructureAndItAdminsAlsoReceiveTheSameSharedAdministrativeRecord() {
        Grievance sharedAdministrative = ticket(9L, GrievanceType.ADMINISTRATIVE);
        sharedAdministrative.setReviewerOnly(false);
        Grievance infrastructureTicket = ticket(10L, GrievanceType.COLLEGE);
        infrastructureTicket.setDepartment(Department.INFRASTRUCTURE);
        Grievance itTicket = ticket(11L, GrievanceType.COLLEGE);
        itTicket.setDepartment(Department.IT);

        when(grievanceRepository.findByDepartmentAndGrievanceTypeNot(
                Department.INFRASTRUCTURE, GrievanceType.ADMINISTRATIVE)).thenReturn(List.of(infrastructureTicket));
        when(grievanceRepository.findByDepartmentAndGrievanceTypeNot(
                Department.IT, GrievanceType.ADMINISTRATIVE)).thenReturn(List.of(itTicket));
        when(grievanceRepository.findByGrievanceTypeAndReviewerOnlyFalse(GrievanceType.ADMINISTRATIVE))
                .thenReturn(List.of(sharedAdministrative));

        AppUser infrastructureAdmin = admin("infrastructure-admin", Department.INFRASTRUCTURE, null);
        AppUser itAdmin = admin("it-admin", Department.IT, null);

        List<Grievance> infrastructureQueue = grievanceService.getGrievancesForDepartmentAdmin(infrastructureAdmin);
        List<Grievance> itQueue = grievanceService.getGrievancesForDepartmentAdmin(itAdmin);

        assertTrue(infrastructureQueue.contains(infrastructureTicket));
        assertTrue(infrastructureQueue.contains(sharedAdministrative));
        assertTrue(itQueue.contains(itTicket));
        assertTrue(itQueue.contains(sharedAdministrative));
    }

    @Test
    void departmentAdminCannotReadAnotherAcademicDepartmentOrHostelTicket() {
        AppUser cseAdmin = admin("cse-admin", Department.ACADEMICS, AcademicDepartment.CSE);
        Grievance iseTicket = ticket(3L, GrievanceType.COLLEGE);
        iseTicket.setAcademicDepartment("ISE");
        Grievance hostelTicket = ticket(4L, GrievanceType.HOSTEL);
        hostelTicket.setAssignedDepartment("HOSTEL");

        assertThrows(AccessDeniedException.class,
                () -> grievanceService.assertDepartmentAdminCanAccess(cseAdmin, iseTicket));
        assertThrows(AccessDeniedException.class,
                () -> grievanceService.assertDepartmentAdminCanAccess(cseAdmin, hostelTicket));
    }

    @Test
    void hostelAdminCannotReadAcademicTicketAndSuperAdminCannotUseDepartmentQueue() {
        AppUser hostelAdmin = admin("hostel-admin", Department.HOSTEL, null);
        Grievance cseTicket = ticket(5L, GrievanceType.COLLEGE);
        cseTicket.setAcademicDepartment("CSE");

        assertThrows(AccessDeniedException.class,
                () -> grievanceService.assertDepartmentAdminCanAccess(hostelAdmin, cseTicket));

        AppUser superAdmin = new AppUser();
        superAdmin.setUsername("root-admin");
        superAdmin.setRole("ROLE_SUPER_ADMIN");
        superAdmin.setDepartment(null);
        assertThrows(AccessDeniedException.class,
                () -> grievanceService.getCollegeGrievancesForAdmin(superAdmin));
    }

    @Test
    void sharedAdministrativeRecordRemainsAccessibleToEveryDepartmentAdmin() {
        AppUser cseAdmin = admin("cse-admin", Department.ACADEMICS, AcademicDepartment.CSE);
        AppUser hostelAdmin = admin("hostel-admin", Department.HOSTEL, null);
        Grievance shared = ticket(6L, GrievanceType.ADMINISTRATIVE);
        shared.setReviewerOnly(false);
        shared.setSharedAdminClaimedBy("legacy-admin");
        shared.setCreatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));

        when(grievanceRepository.findById(6L)).thenReturn(Optional.of(shared));
        when(userRepository.findByUsername("cse-admin")).thenReturn(Optional.of(cseAdmin));
        when(userRepository.findByUsername("hostel-admin")).thenReturn(Optional.of(hostelAdmin));
        when(grievanceRepository.save(any(Grievance.class))).thenAnswer(invocation -> invocation.getArgument(0));

        grievanceService.assertDepartmentAdminCanAccess(cseAdmin, shared);
        grievanceService.assertDepartmentAdminCanAccess(hostelAdmin, shared);

        grievanceService.assignOrUpdatePriority(6L, Priority.HIGH, "Urgent shared administrative issue", "cse-admin");
        grievanceService.assignOrUpdatePriority(6L, Priority.MEDIUM,
                "Follow-up from another department", "hostel-admin");

        assertEquals("legacy-admin", shared.getSharedAdminClaimedBy(),
                "Existing claim metadata is preserved but does not restrict access.");
        verify(priorityAuditLogRepository, times(2)).save(any(PriorityAuditLog.class));
    }

    @Test
    void nullReviewerOnlyValueDefaultsToConfidentialForLegacyRows() {
        Grievance legacyAdministrative = ticket(7L, GrievanceType.ADMINISTRATIVE);
        legacyAdministrative.setReviewerOnly(null);

        assertTrue(legacyAdministrative.isReviewerOnly());
    }

    private AppUser admin(String username, Department department, AcademicDepartment academicDepartment) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setName(username + " display");
        user.setRole("ROLE_DEPT_ADMIN");
        user.setDepartment(department);
        user.setAcademicDepartment(academicDepartment);
        return user;
    }

    private Grievance ticket(Long id, GrievanceType type) {
        Grievance grievance = new Grievance();
        grievance.setId(id);
        grievance.setGrievanceType(type);
        grievance.setStatus(GrievanceStatus.PENDING);
        return grievance;
    }
}
