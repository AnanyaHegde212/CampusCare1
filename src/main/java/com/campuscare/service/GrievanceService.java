package com.campuscare.service;

import com.campuscare.model.*;
import com.campuscare.dto.AdminActionHistoryItem;
import com.campuscare.repository.GrievanceRepository;
import com.campuscare.repository.GrievanceAdminActionRepository;
import com.campuscare.repository.GrievanceStatusHistoryRepository;
import com.campuscare.repository.PriorityAuditLogRepository;
import com.campuscare.repository.ResolverRepository;
import com.campuscare.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class GrievanceService {

    private final GrievanceRepository grievanceRepository;
    private final EmailService emailService;
    private final NotificationService notificationService;
    private final ResolverRepository resolverRepository;
    private final FileStorageService fileStorageService;
    private final PriorityAuditLogRepository priorityAuditLogRepository;
    private final UserRepository userRepository;
    private final GrievanceStatusHistoryRepository statusHistoryRepository;
    private final GrievanceAdminActionRepository adminActionRepository;

    @Autowired
    public GrievanceService(GrievanceRepository grievanceRepository,
                            EmailService emailService,
                            NotificationService notificationService,
                            ResolverRepository resolverRepository,
                            FileStorageService fileStorageService,
                            PriorityAuditLogRepository priorityAuditLogRepository,
                            UserRepository userRepository,
                            GrievanceStatusHistoryRepository statusHistoryRepository,
                            GrievanceAdminActionRepository adminActionRepository) {
        this.grievanceRepository = grievanceRepository;
        this.emailService = emailService;
        this.notificationService = notificationService;
        this.resolverRepository = resolverRepository;
        this.fileStorageService = fileStorageService;
        this.priorityAuditLogRepository = priorityAuditLogRepository;
        this.userRepository = userRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.adminActionRepository = adminActionRepository;
    }

    /** Backward-compatible constructor retained for tests using the status-history implementation. */
    public GrievanceService(GrievanceRepository grievanceRepository,
                            EmailService emailService,
                            NotificationService notificationService,
                            ResolverRepository resolverRepository,
                            FileStorageService fileStorageService,
                            PriorityAuditLogRepository priorityAuditLogRepository,
                            UserRepository userRepository,
                            GrievanceStatusHistoryRepository statusHistoryRepository) {
        this(grievanceRepository, emailService, notificationService, resolverRepository,
                fileStorageService, priorityAuditLogRepository, userRepository, statusHistoryRepository, null);
    }

    /** Backward-compatible constructor retained for the original service tests. */
    public GrievanceService(GrievanceRepository grievanceRepository,
                            EmailService emailService,
                            NotificationService notificationService,
                            ResolverRepository resolverRepository,
                            FileStorageService fileStorageService,
                            PriorityAuditLogRepository priorityAuditLogRepository,
                            UserRepository userRepository) {
        this(grievanceRepository, emailService, notificationService, resolverRepository,
                fileStorageService, priorityAuditLogRepository, userRepository, null, null);
    }

    public List<Grievance> getGrievancesByStudent(String username) {
        return grievanceRepository.findBySubmittedBy(username);
    }

    public List<Grievance> getCollegeGrievancesForAdmin(AppUser admin) {
        requireDepartmentAdmin(admin);
        if (admin.getDepartment() != Department.ACADEMICS || admin.getAcademicDepartment() == null) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "This account is not assigned to an academic department.");
        }
        return getCollegeGrievances(admin.getAcademicDepartment(), admin.getUsername(), admin.getName());
    }

    public List<Grievance> getCollegeGrievances(AcademicDepartment academicDepartment,
                                                   String adminUsername,
                                                   String adminFullName) {
        if (academicDepartment == null) {
            return List.of();
        }
        List<Grievance> departmentGrievances = grievanceRepository
                .findByGrievanceTypeAndAcademicDepartmentIgnoreCase(GrievanceType.COLLEGE, academicDepartment.name());
        return appendSharedAdministrativeGrievances(departmentGrievances, adminUsername, adminFullName);
    }

    public List<Grievance> getHostelGrievancesForAdmin(AppUser admin) {
        requireDepartmentAdmin(admin);
        if (admin.getDepartment() != Department.HOSTEL || admin.getAcademicDepartment() != null) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "This account is not assigned to the Hostel department.");
        }
        return getHostelGrievances(admin.getUsername(), admin.getName());
    }

    public List<Grievance> getHostelGrievances(String adminUsername, String adminFullName) {
        List<Grievance> hostelGrievances = grievanceRepository
                .findByAssignedDepartmentAndGrievanceType("HOSTEL", GrievanceType.HOSTEL);
        return appendSharedAdministrativeGrievances(hostelGrievances, adminUsername, adminFullName);
    }

    public List<Grievance> getGrievancesForDepartmentAdmin(AppUser admin) {
        requireDepartmentAdmin(admin);
        if (admin.getDepartment() == Department.HOSTEL) {
            return getHostelGrievancesForAdmin(admin);
        }
        if (admin.getDepartment() == Department.ACADEMICS) {
            return getCollegeGrievancesForAdmin(admin);
        }
        List<Grievance> ordinary = grievanceRepository.findByDepartmentAndGrievanceTypeNot(
                admin.getDepartment(), GrievanceType.ADMINISTRATIVE);
        return appendSharedAdministrativeGrievances(ordinary, admin.getUsername(), admin.getName());
    }

    public void assertDepartmentAdminCanAccess(AppUser admin, Grievance grievance) {
        requireDepartmentAdmin(admin);
        if (grievance == null) {
            throw new org.springframework.security.access.AccessDeniedException("Grievance access denied.");
        }
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE) {
            if (grievance.isReviewerOnly() || isAccused(grievance, admin.getUsername(), admin.getName())) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "This administrative grievance is not available to this department administrator.");
            }
            // Common administrative complaints are shared across all configured
            // department admins. The legacy claim field must not restrict access.
            return;
        }

        boolean allowed;
        if (admin.getDepartment() == Department.ACADEMICS) {
            allowed = admin.getAcademicDepartment() != null
                    && grievance.getGrievanceType() == GrievanceType.COLLEGE
                    && grievance.getAcademicDepartment() != null
                    && admin.getAcademicDepartment().name().equalsIgnoreCase(grievance.getAcademicDepartment());
        } else if (admin.getDepartment() == Department.HOSTEL) {
            allowed = grievance.getGrievanceType() == GrievanceType.HOSTEL
                    && "HOSTEL".equalsIgnoreCase(grievance.getAssignedDepartment());
        } else {
            allowed = grievance.getDepartment() == admin.getDepartment();
        }
        if (!allowed) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You can only access grievances assigned to your department.");
        }
    }

    private void validateSharedAdministrativeGrievanceAccess(Grievance grievance, String actorUsername) {
        if (grievance == null || grievance.getGrievanceType() != GrievanceType.ADMINISTRATIVE
                || grievance.isReviewerOnly() || actorUsername == null || actorUsername.isBlank()) {
            return;
        }
        AppUser actor = userRepository.findByUsername(actorUsername).orElse(null);
        if (actor == null || !"ROLE_DEPT_ADMIN".equals(actor.getRole())) {
            return;
        }
        // Validate the actor's role, department configuration, and accused-admin
        // exclusion, but do not claim the shared ticket for one administrator.
        assertDepartmentAdminCanAccess(actor, grievance);
    }

    private void requireDepartmentAdmin(AppUser admin) {
        if (admin == null || !"ROLE_DEPT_ADMIN".equals(admin.getRole()) || admin.getDepartment() == null) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "A configured department administrator account is required.");
        }
        if (admin.getDepartment() == Department.ACADEMICS && admin.getAcademicDepartment() == null) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "An academic department assignment is required.");
        }
        if (admin.getDepartment() != Department.ACADEMICS && admin.getAcademicDepartment() != null) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only academic administrators can have an academic department assignment.");
        }
    }

    public List<Grievance> getGrievancesForDeptAdmin(Department department) {
        return getGrievancesForDeptAdmin(department, null, null, null);
    }

    public List<Grievance> getGrievancesForDeptAdmin(Department department,
                                                      AcademicDepartment academicDepartment,
                                                      String adminUsername,
                                                      String adminFullName) {
        // Fail closed: an administrator without a configured department gets no queue.
        if (department == null) {
            return List.of();
        }

        List<Grievance> ordinaryGrievances;
        if (department == Department.ACADEMICS) {
            if (academicDepartment == null) {
                return List.of();
            }
            ordinaryGrievances = grievanceRepository.findByGrievanceTypeAndAcademicDepartmentIgnoreCase(
                    GrievanceType.COLLEGE, academicDepartment.name());
        } else if (department == Department.HOSTEL) {
            ordinaryGrievances = grievanceRepository.findByAssignedDepartmentAndGrievanceType(
                    "HOSTEL", GrievanceType.HOSTEL);
        } else {
            ordinaryGrievances = grievanceRepository.findByDepartmentAndGrievanceTypeNot(
                    department, GrievanceType.ADMINISTRATIVE);
        }
        return appendSharedAdministrativeGrievances(ordinaryGrievances, adminUsername, adminFullName);
    }

    private List<Grievance> appendSharedAdministrativeGrievances(List<Grievance> ordinaryGrievances,
                                                                  String adminUsername,
                                                                  String adminFullName) {
        List<Grievance> result = new java.util.ArrayList<>(ordinaryGrievances);
        // Legacy service callers without a verified administrator identity must not
        // receive shared administrative records. Current controllers pass the account.
        if (adminUsername == null || adminUsername.isBlank()) {
            return result;
        }
        List<Grievance> sharedAdministrative = grievanceRepository
                .findByGrievanceTypeAndReviewerOnlyFalse(GrievanceType.ADMINISTRATIVE);
        for (Grievance grievance : sharedAdministrative) {
            // An accused administrator must not see or process the related complaint.
            if (!isAccused(grievance, adminUsername, adminFullName)) {
                result.add(grievance);
            }
        }
        return result;
    }

    public List<Grievance> getGrievancesByDepartment(Department department) {
        return getGrievancesForDeptAdmin(department);
    }

    public List<Grievance> getGrievancesForSuperAdmin() {
        return grievanceRepository.findByGrievanceTypeNot(GrievanceType.ADMINISTRATIVE);
    }

    public List<Grievance> getAllGrievances() {
        return getGrievancesForSuperAdmin();
    }

    /**
     * Retrieves administrative grievances eligible for a specific independent reviewer.
     * Complaining against a reviewer automatically excludes them from viewing/investigating.
     */
    public List<Grievance> getAdministrativeGrievancesForReviewer(String reviewerUsername, String reviewerFullName) {
        List<Grievance> allAdminGrievances = grievanceRepository.findByGrievanceType(GrievanceType.ADMINISTRATIVE);
        return allAdminGrievances.stream()
                .filter(Grievance::isReviewerOnly)
                .filter(g -> !isAccused(g, reviewerUsername, reviewerFullName))
                .collect(Collectors.toList());
    }

    public boolean isAccused(Grievance g, String username, String fullName) {
        if (username != null && g.getAccusedAdminUsername() != null && g.getAccusedAdminUsername().equalsIgnoreCase(username)) {
            return true;
        }
        if (fullName != null && g.getAccusedAdminName() != null && g.getAccusedAdminName().trim().equalsIgnoreCase(fullName.trim())) {
            return true;
        }
        if (username != null && g.getAccusedAdminName() != null && g.getAccusedAdminName().trim().equalsIgnoreCase(username.trim())) {
            return true;
        }
        return false;
    }

    public Grievance getGrievanceById(Long id) {
        return grievanceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Grievance not found with ID #" + id));
    }

    public List<PriorityAuditLog> getPriorityAuditLogs(Long grievanceId) {
        return priorityAuditLogRepository.findByGrievanceIdOrderByChangedAtDesc(grievanceId);
    }

    @Transactional
    public Grievance submitGrievance(Grievance grievance, String username) {
        grievance.setSubmittedBy(username);
        grievance.setStatus(GrievanceStatus.PENDING);
        grievance.setEscalated(false);
        grievance.setCreatedAt(LocalDateTime.now());
        grievance.setUpdatedAt(LocalDateTime.now());

        // REQUIREMENT 1: Students must NOT be able to assign priority.
        // Newly submitted grievances remain UNASSESSED until authorized admin assigns priority.
        // Do NOT automatically assign MEDIUM or any priority!
        grievance.setPriority(null);
        grievance.setSlaDeadline(null);

        // Department Routing
        if (grievance.getGrievanceType() != null) {
            if (grievance.getGrievanceType() == GrievanceType.HOSTEL) {
                grievance.setAssignedDepartment("HOSTEL");
                if (grievance.getDepartment() == null) {
                    grievance.setDepartment(Department.HOSTEL);
                }
            } else if (grievance.getGrievanceType() == GrievanceType.COLLEGE) {
                grievance.setAssignedDepartment("COLLEGE");
                if (grievance.getDepartment() == null) {
                    grievance.setDepartment(Department.ACADEMICS);
                }
            } else if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE) {
                // A single canonical record is shared by department queues only when the
                // student has not selected the reviewer-only confidential workflow.
                grievance.setAssignedDepartment(grievance.isReviewerOnly() ? "ADMINISTRATION" : "ALL_DEPARTMENTS");
                grievance.setDepartment(null);
                grievance.setAcademicDepartment(null);
                if (grievance.getAdministrativeDepartment() == null || grievance.getAdministrativeDepartment().isBlank()) {
                    grievance.setAdministrativeDepartment("General Administration");
                }
            }
        }

        Grievance savedGrievance = grievanceRepository.save(grievance);
        recordStatusChange(savedGrievance, null, GrievanceStatus.PENDING, username, true);

        // Notifications
        if (savedGrievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE && savedGrievance.isReviewerOnly()) {
            // Route confidential notification to Independent Reviewers
            List<AppUser> reviewers = userRepository.findAll().stream()
                    .filter(u -> "ROLE_INDEPENDENT_REVIEWER".equalsIgnoreCase(u.getRole()))
                    .filter(u -> !isAccused(savedGrievance, u.getUsername(), u.getName()))
                    .toList();
            for (AppUser rev : reviewers) {
                if (rev.getEmail() != null && !rev.getEmail().isBlank()) {
                    emailService.sendAdministrativeGrievanceAlert(rev.getEmail(), savedGrievance);
                }
            }
        } else {
            // Ordinary resolver alert
            Resolver resolver = resolverRepository.findFirstByDepartmentAndActiveTrue(savedGrievance.getAssignedDepartment());
            if (resolver != null) {
                emailService.sendResolverAlert(resolver.getEmail(), savedGrievance);
                notificationService.notifyAdmin(resolver.getPhoneNo(),
                        "URGENT: New Grievance #" + savedGrievance.getId() + " filed. Priority pending review.");
            }
        }

        // Receipt to Student
        if (savedGrievance.getEmail() != null) {
            emailService.sendTicketCreationReceipt(savedGrievance.getEmail(), savedGrievance.getId(),
                    savedGrievance.getTitle(), savedGrievance.getAssignedDepartment());
        }

        return savedGrievance;
    }

    @Transactional
    public Grievance submitGrievanceWithAttachment(Grievance grievance, String username, MultipartFile file, UploadType uploadType) {
        Grievance saved = submitGrievance(grievance, username);
        if (file != null && !file.isEmpty()) {
            Attachment attachment = fileStorageService.saveFile(file, uploadType != null ? uploadType : UploadType.STUDENT_EVIDENCE, saved);
            if (attachment != null) {
                saved.addAttachment(attachment);
            }
        }
        return saved;
    }

    @Transactional
    public Grievance submitGrievanceWithFile(Grievance grievance, String username, MultipartFile file) {
        return submitGrievanceWithAttachment(grievance, username, file, UploadType.STUDENT_EVIDENCE);
    }

    /**
     * REQUIREMENT 2 & 3: Admin-controlled priority assignment and SLA calculation.
     * Preserves: Critical=24h, High=2d, Medium=5d, Low=7d.
     * Uses original submission timestamp (createdAt) to compute deadline.
     * Records mandatory reason, administrator, and timestamp in PriorityAuditLog.
     */
    @Transactional
    public Grievance assignOrUpdatePriority(Long id, Priority newPriority, String reason, String adminUsername) {
        if (newPriority == null) {
            throw new IllegalArgumentException("Priority must be selected (LOW, MEDIUM, HIGH, or CRITICAL).");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("A mandatory reason must be provided for priority assignment or changes.");
        }

        Grievance grievance = getGrievanceById(id);
        validateSharedAdministrativeGrievanceAccess(grievance, adminUsername);
        Priority oldPriority = grievance.getPriority();

        grievance.setPriority(newPriority);
        grievance.recalculateSlaDeadline(); // Recalculates using createdAt
        grievance.setUpdatedAt(LocalDateTime.now());

        String auditNote = "[PRIORITY UPDATE] Priority set from " + (oldPriority != null ? oldPriority : "UNASSESSED")
                + " to " + newPriority + " by " + adminUsername + ". Reason: " + reason.trim();
        grievance.appendResolutionNote(auditNote);

        Grievance saved = grievanceRepository.save(grievance);

        recordAdminAction(saved, adminUsername,
                oldPriority == null ? "PRIORITY_ASSIGNED" : "PRIORITY_CHANGED",
                oldPriority == null ? "Priority assigned" : "Priority changed",
                oldPriority == null ? "UNASSESSED" : oldPriority.name(), newPriority.name(), reason.trim());
        PriorityAuditLog auditLog = new PriorityAuditLog(
                saved, oldPriority, newPriority, adminUsername, reason.trim(), LocalDateTime.now()
        );
        priorityAuditLogRepository.save(auditLog);

        return saved;
    }

    @Transactional
    public Grievance updateAdministrativeWorkflow(Long id, String newStatusStr, String studentUpdates,
                                                  String newInvestigationNotes, MultipartFile proofFile,
                                                  String reviewerUsername) {
        Grievance grievance = getGrievanceById(id);
        if (grievance.getGrievanceType() != GrievanceType.ADMINISTRATIVE || !grievance.isReviewerOnly()) {
            throw new IllegalStateException("Only reviewer-only Administrative Grievances can be updated through the independent reviewer workflow.");
        }

        GrievanceStatus previousStatus = grievance.getStatus();
        String previousReviewer = grievance.getAssignedReviewer();
        if (newStatusStr != null && !newStatusStr.isBlank()) {
            GrievanceStatus newStatus = parseStatus(newStatusStr);
            if (!List.of(GrievanceStatus.PENDING, GrievanceStatus.UNDER_INVESTIGATION,
                    GrievanceStatus.ACTION_TAKEN, GrievanceStatus.RESOLVED).contains(newStatus)) {
                throw new IllegalArgumentException("Unsupported status for an administrative grievance: " + newStatus);
            }
            grievance.setStatus(newStatus);
            if (newStatus == GrievanceStatus.RESOLVED && grievance.getResolvedAt() == null) {
                grievance.setResolvedAt(LocalDateTime.now());
            } else if (newStatus != GrievanceStatus.RESOLVED && previousStatus == GrievanceStatus.RESOLVED) {
                grievance.setResolvedAt(null);
            }
        }

        if (studentUpdates != null && !studentUpdates.trim().isEmpty()) {
            grievance.setStudentUpdateNotes(studentUpdates.trim());
            grievance.setActionTakenRemarks(studentUpdates.trim());
        }

        if (newInvestigationNotes != null && !newInvestigationNotes.trim().isEmpty()) {
            String timestamp = LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            String noteEntry = "[" + timestamp + " - " + reviewerUsername + "]: " + newInvestigationNotes.trim();
            if (grievance.getInvestigationNotes() == null || grievance.getInvestigationNotes().isBlank()) {
                grievance.setInvestigationNotes(noteEntry);
            } else {
                grievance.setInvestigationNotes(grievance.getInvestigationNotes() + "\n" + noteEntry);
            }
        }

        grievance.setAssignedReviewer(reviewerUsername);
        grievance.setUpdatedAt(LocalDateTime.now());

        if (proofFile != null && !proofFile.isEmpty()) {
            Attachment attachment = fileStorageService.saveFile(proofFile, UploadType.RESOLVER_PROOF, grievance);
            if (attachment != null) {
                grievance.addAttachment(attachment);
            }
        }

        Grievance saved = grievanceRepository.save(grievance);
        if (previousStatus != saved.getStatus()) {
            recordAdminAction(saved, reviewerUsername, "STATUS_UPDATED", "Administrative grievance status updated",
                    previousStatus == null ? null : previousStatus.name(),
                    saved.getStatus() == null ? null : saved.getStatus().name(), studentUpdates);
        }
        if (studentUpdates != null && !studentUpdates.trim().isEmpty()) {
            recordAdminAction(saved, reviewerUsername, "STUDENT_UPDATE_POSTED",
                    "Administrative update shared with the student", null, null, studentUpdates.trim());
        }
        if (newInvestigationNotes != null && !newInvestigationNotes.trim().isEmpty()) {
            recordAdminAction(saved, reviewerUsername, "INVESTIGATION_NOTE_ADDED",
                    "Investigation note added", null, null, newInvestigationNotes.trim());
        }
        if (previousReviewer == null || !previousReviewer.equalsIgnoreCase(reviewerUsername)) {
            recordAdminAction(saved, reviewerUsername, "REVIEWER_ASSIGNED",
                    "Independent reviewer assigned to the grievance", previousReviewer, reviewerUsername, null);
        }
        if (proofFile != null && !proofFile.isEmpty()) {
            recordAdminAction(saved, reviewerUsername, "PROOF_ATTACHMENT_ADDED",
                    "Resolution or investigation evidence attached", null, proofFile.getOriginalFilename(), null);
        }
        recordStatusChange(saved, previousStatus, saved.getStatus(), reviewerUsername, true);

        if (saved.getStatus() == GrievanceStatus.RESOLVED && saved.getEmail() != null) {
            emailService.sendResolutionNotification(saved.getEmail(), saved.getId(), saved.getTitle(),
                    saved.getStudentUpdateNotes() != null ? saved.getStudentUpdateNotes() : "Administrative complaint addressed and resolved by Independent Review.");
        }

        return saved;
    }

    @Transactional
    public Grievance markAsAwaitingVerification(Long id, String resolutionNotes) {
        return markAsAwaitingVerification(id, resolutionNotes, "SYSTEM");
    }

    @Transactional
    public Grievance markAsAwaitingVerification(Long id, String resolutionNotes, String updatedBy) {
        Grievance grievance = getGrievanceById(id);
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE && grievance.isReviewerOnly()) {
            throw new IllegalStateException("Confidential administrative grievances use the independent reviewer workflow.");
        }
        validateSharedAdministrativeGrievanceAccess(grievance, updatedBy);
        if (resolutionNotes == null || resolutionNotes.isBlank()) {
            throw new IllegalArgumentException("Resolution notes are required before requesting student verification.");
        }
        if (grievance.getStatus() == GrievanceStatus.RESOLVED) {
            throw new IllegalStateException("A resolved grievance cannot be moved back to awaiting verification.");
        }
        GrievanceStatus previousStatus = grievance.getStatus();
        grievance.setStatus(GrievanceStatus.AWAITING_VERIFICATION);
        grievance.setResolutionNotes(resolutionNotes);
        grievance.setUpdatedAt(LocalDateTime.now());
        Grievance saved = grievanceRepository.save(grievance);
        recordAdminAction(saved, updatedBy, "RESOLUTION_SENT_FOR_VERIFICATION",
                "Resolution submitted for student verification",
                previousStatus == null ? null : previousStatus.name(), saved.getStatus().name(), resolutionNotes.trim());
        recordStatusChange(saved, previousStatus, saved.getStatus(), updatedBy, true);
        return saved;
    }

    @Transactional
    public Grievance markAsAwaitingVerificationWithAttachment(Long id, String resolutionNotes,
                                                                 MultipartFile file, UploadType uploadType) {
        return markAsAwaitingVerificationWithAttachment(id, resolutionNotes, file, uploadType, "SYSTEM");
    }

    @Transactional
    public Grievance markAsAwaitingVerificationWithAttachment(Long id, String resolutionNotes,
                                                                 MultipartFile file, UploadType uploadType,
                                                                 String updatedBy) {
        Grievance grievance = markAsAwaitingVerification(id, resolutionNotes, updatedBy);
        if (file != null && !file.isEmpty()) {
            Attachment attachment = fileStorageService.saveFile(file,
                    uploadType != null ? uploadType : UploadType.RESOLVER_PROOF, grievance);
            if (attachment != null) {
                grievance.addAttachment(attachment);
                recordAdminAction(grievance, updatedBy, "PROOF_ATTACHMENT_ADDED",
                        "Resolution evidence attached", null, file.getOriginalFilename(), null);
            }
        }
        return grievance;
    }

    @Transactional
    public Grievance markAsAwaitingVerificationWithFile(Long id, String resolutionNotes, MultipartFile file) {
        return markAsAwaitingVerificationWithAttachment(id, resolutionNotes, file, UploadType.RESOLVER_PROOF);
    }

    @Transactional
    public Grievance resolveGrievance(Long id) {
        return resolveGrievance(id, "SYSTEM");
    }

    @Transactional
    public Grievance resolveGrievance(Long id, String updatedBy) {
        return updateStatusWithAttachment(id, "RESOLVED", "Issue successfully resolved by administration.",
                null, UploadType.RESOLVER_PROOF, updatedBy);
    }

    @Transactional
    public Grievance updateStatus(Long id, String newStatus, String actionRemarks) {
        return updateStatus(id, newStatus, actionRemarks, "SYSTEM");
    }

    @Transactional
    public Grievance updateStatus(Long id, String newStatus, String actionRemarks, String updatedBy) {
        return updateStatusWithAttachment(id, newStatus, actionRemarks, null, UploadType.RESOLVER_PROOF, updatedBy);
    }

    @Transactional
    public Grievance updateStatusWithAttachment(Long id, String newStatus, String actionRemarks,
                                                MultipartFile file, UploadType uploadType) {
        return updateStatusWithAttachment(id, newStatus, actionRemarks, file, uploadType, "SYSTEM");
    }

    @Transactional
    public Grievance updateStatusWithAttachment(Long id, String newStatus, String actionRemarks,
                                                MultipartFile file, UploadType uploadType, String updatedBy) {
        Grievance grievance = getGrievanceById(id);
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE && grievance.isReviewerOnly()) {
            throw new IllegalStateException("Confidential administrative grievances must use the independent reviewer workflow.");
        }
        validateSharedAdministrativeGrievanceAccess(grievance, updatedBy);
        GrievanceStatus requestedStatus = parseStatus(newStatus);
        if (!List.of(GrievanceStatus.PENDING, GrievanceStatus.ASSIGNED, GrievanceStatus.IN_PROGRESS,
                GrievanceStatus.AWAITING_VERIFICATION, GrievanceStatus.RESOLVED, GrievanceStatus.ESCALATED)
                .contains(requestedStatus)) {
            throw new IllegalArgumentException("This status is not valid for an ordinary grievance: " + requestedStatus);
        }
        if (actionRemarks == null || actionRemarks.isBlank()) {
            throw new IllegalArgumentException("Action taken remarks are required.");
        }
        GrievanceStatus previousStatus = grievance.getStatus();
        grievance.setStatus(requestedStatus);
        grievance.setActionTakenRemarks(actionRemarks.trim());
        grievance.setUpdatedAt(LocalDateTime.now());

        if (grievance.getStatus() == GrievanceStatus.RESOLVED && grievance.getResolvedAt() == null) {
            grievance.setResolvedAt(LocalDateTime.now());
        } else if (grievance.getStatus() != GrievanceStatus.RESOLVED && previousStatus == GrievanceStatus.RESOLVED) {
            grievance.setResolvedAt(null);
        }

        if (file != null && !file.isEmpty()) {
            Attachment attachment = fileStorageService.saveFile(file,
                    uploadType != null ? uploadType : UploadType.RESOLVER_PROOF, grievance);
            if (attachment != null) {
                grievance.addAttachment(attachment);
            }
        }

        Grievance savedGrievance = grievanceRepository.save(grievance);
        // Keep an audit event even when the selected status is unchanged: the remarks,
        // evidence or administrative action may still have changed.
        recordAdminAction(savedGrievance, updatedBy,
                previousStatus == savedGrievance.getStatus() ? "ADMIN_ACTION_RECORDED" : "STATUS_UPDATED",
                previousStatus == savedGrievance.getStatus() ? "Administrative action / remarks updated" : "Grievance status updated",
                previousStatus == null ? null : previousStatus.name(),
                savedGrievance.getStatus() == null ? null : savedGrievance.getStatus().name(), actionRemarks.trim());
        recordStatusChange(savedGrievance, previousStatus, savedGrievance.getStatus(), updatedBy, true);
        if (file != null && !file.isEmpty()) {
            recordAdminAction(savedGrievance, updatedBy, "PROOF_ATTACHMENT_ADDED",
                    "Resolution evidence attached", null, file.getOriginalFilename(), null);
        }

        if (savedGrievance.getStatus() == GrievanceStatus.RESOLVED && savedGrievance.getEmail() != null) {
            emailService.sendResolutionNotification(savedGrievance.getEmail(), savedGrievance.getId(),
                    savedGrievance.getTitle(), actionRemarks);
        }

        return savedGrievance;
    }

    @Transactional
    public Grievance reopenGrievance(Long id, String feedback) {
        return reopenGrievance(id, feedback, "SYSTEM");
    }

    @Transactional
    public Grievance reopenGrievance(Long id, String feedback, String updatedBy) {
        Grievance grievance = getGrievanceById(id);
        if (grievance.getStatus() != GrievanceStatus.RESOLVED) {
            throw new IllegalStateException("Only resolved grievances can be reopened.");
        }
        GrievanceStatus previousStatus = grievance.getStatus();
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE && grievance.isReviewerOnly()) {
            grievance.setStatus(GrievanceStatus.UNDER_INVESTIGATION);
            String existingUpdates = grievance.getStudentUpdateNotes() != null ? grievance.getStudentUpdateNotes() : "";
            grievance.setStudentUpdateNotes((existingUpdates.isBlank() ? "" : existingUpdates + "\n")
                    + "[REOPENED BY STUDENT]: " + feedback);
        } else {
            grievance.setStatus(GrievanceStatus.IN_PROGRESS);
            String currentNotes = grievance.getResolutionNotes() != null ? grievance.getResolutionNotes() : "";
            grievance.setResolutionNotes(currentNotes + "\n[REOPENED BY STUDENT]: " + feedback);
        }
        grievance.setResolvedAt(null);
        grievance.setUpdatedAt(LocalDateTime.now());
        Grievance saved = grievanceRepository.save(grievance);
        recordStatusChange(saved, previousStatus, saved.getStatus(), updatedBy, true);
        return saved;
    }

    /**
     * Returns an activity timeline for the Super Admin. New audit rows are combined
     * with the older status/priority audit tables for events that pre-date this feature.
     */
    public List<AdminActionHistoryItem> getAdminActionHistory(Long grievanceId) {
        List<AdminActionHistoryItem> timeline = new java.util.ArrayList<>();
        List<GrievanceAdminAction> savedActions = adminActionRepository == null
                ? List.of() : adminActionRepository.findByGrievanceIdOrderByPerformedAtAsc(grievanceId);
        LocalDateTime firstNewAuditAt = savedActions.isEmpty() ? null : savedActions.get(0).getPerformedAt();

        if (statusHistoryRepository != null) {
            List<GrievanceStatusHistory> oldStatuses = statusHistoryRepository.findByGrievanceIdOrderByUpdatedAtAsc(grievanceId);
            String previousStatus = null;
            for (GrievanceStatusHistory history : oldStatuses) {
                boolean predatesNewAudit = firstNewAuditAt == null
                        || (history.getUpdatedAt() != null && history.getUpdatedAt().isBefore(firstNewAuditAt));
                String updatedBy = history.getUpdatedBy();
                boolean studentEvent = updatedBy != null
                        && updatedBy.regionMatches(true, 0, "STUDENT:", 0, 8);
                if (predatesNewAudit && !studentEvent) {
                    ActorSummary actor = resolveActor(updatedBy);
                    if (isAdministratorRole(actor.role)) {
                        timeline.add(new AdminActionHistoryItem("STATUS_UPDATED", "Grievance status updated",
                                actor.name, actor.role, actor.department, previousStatus, history.getStatus(),
                                null, history.getUpdatedAt()));
                    }
                }
                previousStatus = history.getStatus();
            }
        }

        if (priorityAuditLogRepository != null) {
            for (PriorityAuditLog history : priorityAuditLogRepository.findByGrievanceIdOrderByChangedAtDesc(grievanceId)) {
                if (firstNewAuditAt == null || (history.getChangedAt() != null && history.getChangedAt().isBefore(firstNewAuditAt))) {
                    ActorSummary actor = resolveActor(history.getChangedBy());
                    if (isAdministratorRole(actor.role)) {
                        timeline.add(new AdminActionHistoryItem("PRIORITY_CHANGED",
                                history.getOldPriority() == null ? "Priority assigned" : "Priority changed",
                                actor.name, actor.role, actor.department,
                                history.getOldPriority() == null ? "UNASSESSED" : history.getOldPriority().name(),
                                history.getNewPriority() == null ? null : history.getNewPriority().name(),
                                history.getReason(), history.getChangedAt()));
                    }
                }
            }
        }

        for (GrievanceAdminAction action : savedActions) {
            timeline.add(new AdminActionHistoryItem(action.getActionType(), action.getDescription(),
                    action.getPerformedByName(), action.getPerformedByRole(), action.getPerformedByDepartment(),
                    action.getPreviousValue(), action.getNewValue(), action.getRemarks(), action.getPerformedAt()));
        }
        timeline.sort(java.util.Comparator.comparing(AdminActionHistoryItem::getPerformedAt,
                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())));
        return timeline;
    }

    private boolean isAdministratorRole(String role) {
        return "ROLE_DEPT_ADMIN".equals(role)
                || "ROLE_SUPER_ADMIN".equals(role)
                || "ROLE_INDEPENDENT_REVIEWER".equals(role);
    }

    private void recordAdminAction(Grievance grievance, String actorUsername, String actionType,
                                   String description, String previousValue, String newValue, String remarks) {
        if (adminActionRepository == null || grievance == null || actorUsername == null || actorUsername.isBlank()) {
            return;
        }
        String actor = actorUsername.trim();
        if ("SYSTEM".equalsIgnoreCase(actor) || actor.regionMatches(true, 0, "STUDENT:", 0, 8)) {
            return;
        }
        AppUser user = userRepository == null ? null : userRepository.findByUsername(actor).orElse(null);
        String role = user == null || user.getRole() == null ? "ADMIN" : user.getRole();
        if (!(role.equals("ROLE_DEPT_ADMIN") || role.equals("ROLE_SUPER_ADMIN")
                || role.equals("ROLE_INDEPENDENT_REVIEWER"))) {
            return;
        }
        String department = null;
        if (user != null) {
            department = user.getAcademicDepartment() != null
                    ? user.getAcademicDepartment().name()
                    : (user.getDepartment() == null ? null : user.getDepartment().name());
        }
        GrievanceAdminAction entry = new GrievanceAdminAction();
        entry.setGrievance(grievance);
        entry.setActionType(actionType);
        entry.setDescription(description);
        entry.setPerformedByUsername(actor);
        entry.setPerformedByName(user != null && user.getName() != null ? user.getName() : actor);
        entry.setPerformedByRole(role);
        entry.setPerformedByDepartment(department);
        entry.setPreviousValue(previousValue);
        entry.setNewValue(newValue);
        entry.setRemarks(remarks);
        entry.setPerformedAt(LocalDateTime.now());
        adminActionRepository.save(entry);
    }

    private ActorSummary resolveActor(String username) {
        if (username == null || username.isBlank()) return new ActorSummary("Unknown", "Unknown", null);
        AppUser user = userRepository == null ? null : userRepository.findByUsername(username).orElse(null);
        if (user == null) return new ActorSummary(username, "Historical account", null);
        String department = user.getAcademicDepartment() != null
                ? user.getAcademicDepartment().name()
                : (user.getDepartment() == null ? null : user.getDepartment().name());
        return new ActorSummary(user.getName() == null ? username : user.getName(), user.getRole(), department);
    }

    private static class ActorSummary {
        private final String name;
        private final String role;
        private final String department;
        private ActorSummary(String name, String role, String department) {
            this.name = name; this.role = role; this.department = department;
        }
    }

    public List<GrievanceStatusHistory> getStatusHistory(Long grievanceId) {
        if (statusHistoryRepository == null) return List.of();
        return statusHistoryRepository.findByGrievanceIdOrderByUpdatedAtAsc(grievanceId);
    }

    private GrievanceStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("A grievance status must be selected.");
        }
        String normalized = status.trim().toUpperCase().replace(' ', '_');
        try {
            return GrievanceStatus.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid grievance status: " + status, ex);
        }
    }

    private void recordStatusChange(Grievance grievance, GrievanceStatus previous,
                                    GrievanceStatus current, String updatedBy) {
        recordStatusChange(grievance, previous, current, updatedBy, false);
    }

    private void recordStatusChange(Grievance grievance, GrievanceStatus previous,
                                    GrievanceStatus current, String updatedBy, boolean recordUnchangedStatus) {
        if (statusHistoryRepository == null || current == null
                || (!recordUnchangedStatus && current == previous)) {
            return;
        }
        String actor = updatedBy == null || updatedBy.isBlank() ? "SYSTEM" : updatedBy.trim();
        statusHistoryRepository.save(new GrievanceStatusHistory(
                grievance.getId(), current.name(), LocalDateTime.now(), actor));
    }
}
