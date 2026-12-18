package com.campuscare.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "priority_audit_logs")
public class PriorityAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grievance_id", nullable = false)
    @JsonIgnore
    private Grievance grievance;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_priority")
    private Priority oldPriority;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_priority", nullable = false)
    private Priority newPriority;

    @Column(name = "changed_by", nullable = false)
    private String changedBy;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    public PriorityAuditLog() {
    }

    public PriorityAuditLog(Grievance grievance, Priority oldPriority, Priority newPriority, String changedBy, String reason, LocalDateTime changedAt) {
        this.grievance = grievance;
        this.oldPriority = oldPriority;
        this.newPriority = newPriority;
        this.changedBy = changedBy;
        this.reason = reason;
        this.changedAt = changedAt != null ? changedAt : LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Grievance getGrievance() {
        return grievance;
    }

    public void setGrievance(Grievance grievance) {
        this.grievance = grievance;
    }

    public Priority getOldPriority() {
        return oldPriority;
    }

    public void setOldPriority(Priority oldPriority) {
        this.oldPriority = oldPriority;
    }

    public Priority getNewPriority() {
        return newPriority;
    }

    public void setNewPriority(Priority newPriority) {
        this.newPriority = newPriority;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(String changedBy) {
        this.changedBy = changedBy;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }

    public void setChangedAt(LocalDateTime changedAt) {
        this.changedAt = changedAt;
    }
}
