package com.campuscare.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "grievances")
@EntityListeners(AuditingEntityListener.class)
public class Grievance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String studentName;
    private String usn;
    private String email;
    private String phoneNo;
    @Size(max = 50, message = "Room / lab number cannot exceed 50 characters")
    private String roomNo;
    private String submittedBy; // Username

    @Column(name = "is_anonymous")
    private Boolean anonymous = false;

    /**
     * Existing ADMINISTRATIVE submissions were confidential by design. A null value
     * on a legacy row is therefore interpreted as reviewer-only (fail closed).
     */
    @Column(name = "reviewer_only")
    private Boolean reviewerOnly = true;

    @NotBlank(message = "Title is required")
    @Size(min = 5, max = 150, message = "Title must be between 5 and 150 characters")
    private String title;

    @NotBlank(message = "Description is required")
    @Size(min = 10, max = 2000, message = "Description must be between 10 and 2000 characters")
    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    private GrievanceType grievanceType;

    private String category;
    
    private String assignedDepartment;

    /** First department administrator to take ownership of a shared administrative complaint. */
    @Column(name = "shared_admin_claimed_by", length = 100)
    private String sharedAdminClaimedBy;

    @Enumerated(EnumType.STRING)
    private Department department;

    @Size(max = 100, message = "Hostel block cannot exceed 100 characters")
    private String hostelBlock;
    private String academicDepartment;
    @Size(max = 100, message = "College block cannot exceed 100 characters")
    private String collegeBlock;
    @Size(max = 100, message = "Classroom / lab cannot exceed 100 characters")
    private String classroomOrLab;

    // Administrative Grievance specific fields
    private String accusedAdminName;
    private String accusedAdminDesignation;
    private String accusedAdminUsername;
    private String administrativeDepartment;
    private String concernCategory;
    private String incidentDate;
    private String incidentLocation;

    @Column(columnDefinition = "TEXT")
    private String investigationNotes; // Strictly confidential internal investigation notes

    private String assignedReviewer; // Username of independent reviewer

    @Column(columnDefinition = "TEXT")
    private String studentUpdateNotes; // Update message visible to student

    @Enumerated(EnumType.STRING)
    private Priority priority; // Nullable: unassessed until assigned by administrator

    @Enumerated(EnumType.STRING)
    private GrievanceStatus status;

    private LocalDateTime slaDeadline;

    @Column(columnDefinition = "TEXT")
    private String resolutionNotes;
    
    @Column(columnDefinition = "TEXT")
    private String actionTakenRemarks;

    @Column(name = "is_escalated", nullable = false)
    private boolean isEscalated = false;

    @Column(name = "escalated_at")
    private LocalDateTime escalatedAt;

    @OneToMany(mappedBy = "grievance", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    private List<Attachment> attachments = new ArrayList<>();

    @OneToMany(mappedBy = "grievance", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    private List<PriorityAuditLog> priorityAuditLogs = new ArrayList<>();

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    private LocalDateTime resolvedAt;

    /** Optimistic locking prevents two administrators overwriting each other's updates. */
    @Version
    @Column(nullable = false, columnDefinition = "BIGINT DEFAULT 0")
    private Long version = 0L;

    public Grievance() {
    }

    // Getters and Setters

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public String getUsn() { return usn; }
    public void setUsn(String usn) { this.usn = usn; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhoneNo() { return phoneNo; }
    public void setPhoneNo(String phoneNo) { this.phoneNo = phoneNo; }
    public String getRoomNo() { return roomNo; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }
    public String getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(String submittedBy) { this.submittedBy = submittedBy; }
    public Boolean getAnonymous() { return anonymous != null ? anonymous : false; }
    public void setAnonymous(Boolean anonymous) { this.anonymous = anonymous; }
    public boolean isReviewerOnly() { return reviewerOnly == null || reviewerOnly; }
    public void setReviewerOnly(Boolean reviewerOnly) { this.reviewerOnly = reviewerOnly; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public GrievanceType getGrievanceType() { return grievanceType; }
    public void setGrievanceType(GrievanceType grievanceType) { this.grievanceType = grievanceType; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getAssignedDepartment() { return assignedDepartment; }
    public void setAssignedDepartment(String assignedDepartment) { this.assignedDepartment = assignedDepartment; }
    public String getSharedAdminClaimedBy() { return sharedAdminClaimedBy; }
    public void setSharedAdminClaimedBy(String sharedAdminClaimedBy) { this.sharedAdminClaimedBy = sharedAdminClaimedBy; }
    public Department getDepartment() { return department; }
    public void setDepartment(Department department) { this.department = department; }
    public String getHostelBlock() { return hostelBlock; }
    public void setHostelBlock(String hostelBlock) { this.hostelBlock = hostelBlock; }
    public String getAcademicDepartment() { return academicDepartment; }
    public void setAcademicDepartment(String academicDepartment) { this.academicDepartment = academicDepartment; }
    public String getCollegeBlock() { return collegeBlock; }
    public void setCollegeBlock(String collegeBlock) { this.collegeBlock = collegeBlock; }
    public String getClassroomOrLab() { return classroomOrLab; }
    public void setClassroomOrLab(String classroomOrLab) { this.classroomOrLab = classroomOrLab; }

    public String getAccusedAdminName() { return accusedAdminName; }
    public void setAccusedAdminName(String accusedAdminName) { this.accusedAdminName = accusedAdminName; }
    public String getAccusedAdminDesignation() { return accusedAdminDesignation; }
    public void setAccusedAdminDesignation(String accusedAdminDesignation) { this.accusedAdminDesignation = accusedAdminDesignation; }
    public String getAccusedAdminUsername() { return accusedAdminUsername; }
    public void setAccusedAdminUsername(String accusedAdminUsername) { this.accusedAdminUsername = accusedAdminUsername; }
    public String getAdministrativeDepartment() { return administrativeDepartment; }
    public void setAdministrativeDepartment(String administrativeDepartment) { this.administrativeDepartment = administrativeDepartment; }
    public String getConcernCategory() { return concernCategory; }
    public void setConcernCategory(String concernCategory) { this.concernCategory = concernCategory; }
    public String getIncidentDate() { return incidentDate; }
    public void setIncidentDate(String incidentDate) { this.incidentDate = incidentDate; }
    public String getIncidentLocation() { return incidentLocation; }
    public void setIncidentLocation(String incidentLocation) { this.incidentLocation = incidentLocation; }

    public String getInvestigationNotes() { return investigationNotes; }
    public void setInvestigationNotes(String investigationNotes) { this.investigationNotes = investigationNotes; }
    public String getAssignedReviewer() { return assignedReviewer; }
    public void setAssignedReviewer(String assignedReviewer) { this.assignedReviewer = assignedReviewer; }
    public String getStudentUpdateNotes() { return studentUpdateNotes; }
    public void setStudentUpdateNotes(String studentUpdateNotes) { this.studentUpdateNotes = studentUpdateNotes; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public GrievanceStatus getStatus() { return status; }
    public void setStatus(GrievanceStatus status) { this.status = status; }
    public LocalDateTime getSlaDeadline() { return slaDeadline; }
    public void setSlaDeadline(LocalDateTime slaDeadline) { this.slaDeadline = slaDeadline; }
    public String getResolutionNotes() { return resolutionNotes; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }
    public String getActionTakenRemarks() { return actionTakenRemarks; }
    public void setActionTakenRemarks(String actionTakenRemarks) { this.actionTakenRemarks = actionTakenRemarks; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }

    public boolean isEscalated() { return isEscalated; }
    public void setEscalated(boolean isEscalated) { this.isEscalated = isEscalated; }
    public boolean getIsEscalated() { return isEscalated; }
    public void setIsEscalated(boolean isEscalated) { this.isEscalated = isEscalated; }

    public LocalDateTime getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(LocalDateTime escalatedAt) { this.escalatedAt = escalatedAt; }

    public List<Attachment> getAttachments() {
        return attachments != null ? attachments : new ArrayList<>();
    }

    public void setAttachments(List<Attachment> attachments) {
        this.attachments = attachments;
    }

    public void addAttachment(Attachment attachment) {
        if (this.attachments == null) {
            this.attachments = new ArrayList<>();
        }
        this.attachments.add(attachment);
        attachment.setGrievance(this);
    }

    public List<PriorityAuditLog> getPriorityAuditLogs() {
        return priorityAuditLogs != null ? priorityAuditLogs : new ArrayList<>();
    }

    public void setPriorityAuditLogs(List<PriorityAuditLog> priorityAuditLogs) {
        this.priorityAuditLogs = priorityAuditLogs;
    }

    public List<Attachment> getStudentEvidenceAttachments() {
        if (attachments == null) return List.of();
        return attachments.stream()
                .filter(a -> a.getUploadType() == UploadType.STUDENT_EVIDENCE)
                .toList();
    }

    public List<Attachment> getResolverProofAttachments() {
        if (attachments == null) return List.of();
        return attachments.stream()
                .filter(a -> a.getUploadType() == UploadType.RESOLVER_PROOF)
                .toList();
    }

    public boolean isUnassessed() {
        return priority == null;
    }

    public boolean isAdministrative() {
        return grievanceType == GrievanceType.ADMINISTRATIVE;
    }

    public boolean isCollege() {
        return grievanceType == GrievanceType.COLLEGE;
    }

    public boolean isHostel() {
        return grievanceType == GrievanceType.HOSTEL;
    }

    public void recalculateSlaDeadline() {
        if (this.priority == null) {
            this.slaDeadline = null;
            return;
        }
        LocalDateTime baseTime = this.createdAt != null ? this.createdAt : LocalDateTime.now();
        switch (this.priority) {
            case CRITICAL -> this.slaDeadline = baseTime.plusHours(24);
            case HIGH -> this.slaDeadline = baseTime.plusDays(2);
            case MEDIUM -> this.slaDeadline = baseTime.plusDays(5);
            case LOW -> this.slaDeadline = baseTime.plusDays(7);
        }
    }

    public void appendResolutionNote(String note) {
        if (this.resolutionNotes == null || this.resolutionNotes.trim().isEmpty()) {
            this.resolutionNotes = note;
        } else {
            this.resolutionNotes = this.resolutionNotes + "\n" + note;
        }
    }

    public String getResolutionTimeFormatted() {
        if (createdAt == null || resolvedAt == null) return "N/A";
        java.time.Duration duration = java.time.Duration.between(createdAt, resolvedAt);
        long days = duration.toDays();
        long hours = duration.toHoursPart();
        long minutes = duration.toMinutesPart();
        
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append(" days, ");
        if (hours > 0 || days > 0) sb.append(hours).append(" hours, ");
        sb.append(minutes).append(" mins");
        return sb.toString();
    }

    public boolean isOverdue() {
        if (priority == null || slaDeadline == null || status == GrievanceStatus.RESOLVED || status == GrievanceStatus.AWAITING_VERIFICATION) {
            return false;
        }
        return LocalDateTime.now().isAfter(slaDeadline);
    }
}
