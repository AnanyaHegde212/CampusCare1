package com.campuscare.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Persistent audit event for an administrator/reviewer action on a grievance. */
@Entity
@Table(name = "grievance_admin_actions", indexes = {
        @Index(name = "idx_grievance_admin_actions_grievance_time", columnList = "grievance_id, performed_at")
})
public class GrievanceAdminAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grievance_id", nullable = false)
    private Grievance grievance;

    @Column(name = "action_type", nullable = false, length = 60)
    private String actionType;

    @Column(name = "description", nullable = false, length = 300)
    private String description;

    @Column(name = "performed_by_username", nullable = false, length = 100)
    private String performedByUsername;

    @Column(name = "performed_by_name", nullable = false, length = 150)
    private String performedByName;

    @Column(name = "performed_by_role", nullable = false, length = 60)
    private String performedByRole;

    @Column(name = "performed_by_department", length = 100)
    private String performedByDepartment;

    @Column(name = "previous_value", length = 500)
    private String previousValue;

    @Column(name = "new_value", length = 500)
    private String newValue;

    @Column(columnDefinition = "TEXT")
    private String remarks;

    @Column(name = "performed_at", nullable = false)
    private LocalDateTime performedAt;

    public GrievanceAdminAction() { }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Grievance getGrievance() { return grievance; }
    public void setGrievance(Grievance grievance) { this.grievance = grievance; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPerformedByUsername() { return performedByUsername; }
    public void setPerformedByUsername(String performedByUsername) { this.performedByUsername = performedByUsername; }
    public String getPerformedByName() { return performedByName; }
    public void setPerformedByName(String performedByName) { this.performedByName = performedByName; }
    public String getPerformedByRole() { return performedByRole; }
    public void setPerformedByRole(String performedByRole) { this.performedByRole = performedByRole; }
    public String getPerformedByDepartment() { return performedByDepartment; }
    public void setPerformedByDepartment(String performedByDepartment) { this.performedByDepartment = performedByDepartment; }
    public String getPreviousValue() { return previousValue; }
    public void setPreviousValue(String previousValue) { this.previousValue = previousValue; }
    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public LocalDateTime getPerformedAt() { return performedAt; }
    public void setPerformedAt(LocalDateTime performedAt) { this.performedAt = performedAt; }
}
