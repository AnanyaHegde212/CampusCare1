package com.campuscare.dto;

import java.time.LocalDateTime;

/** Display model used by the Super Admin activity history. */
public class AdminActionHistoryItem {
    private final String actionType;
    private final String description;
    private final String performedBy;
    private final String role;
    private final String department;
    private final String previousValue;
    private final String newValue;
    private final String remarks;
    private final LocalDateTime performedAt;

    public AdminActionHistoryItem(String actionType, String description, String performedBy,
                                  String role, String department, String previousValue,
                                  String newValue, String remarks, LocalDateTime performedAt) {
        this.actionType = actionType;
        this.description = description;
        this.performedBy = performedBy;
        this.role = role;
        this.department = department;
        this.previousValue = previousValue;
        this.newValue = newValue;
        this.remarks = remarks;
        this.performedAt = performedAt;
    }

    public String getActionType() { return actionType; }
    public String getDescription() { return description; }
    public String getPerformedBy() { return performedBy; }
    public String getRole() { return role; }
    public String getDepartment() { return department; }
    public String getPreviousValue() { return previousValue; }
    public String getNewValue() { return newValue; }
    public String getRemarks() { return remarks; }
    public LocalDateTime getPerformedAt() { return performedAt; }
}
