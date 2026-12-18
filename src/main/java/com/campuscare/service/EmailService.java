package com.campuscare.service;

import com.campuscare.model.Grievance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    // Uses the Gmail/SMTP account configured in application.properties or environment variables.
    @Value("${spring.mail.username:}")
    private String fromEmail;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");

    @Async
    public void sendTicketCreationReceipt(String toEmail, Long ticketId, String title, String assignedDept) {
        if (!mailEnabled) return;
        if (toEmail == null || toEmail.trim().isEmpty())
            return;
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("Ticket Created: #" + ticketId + " - " + title);
            message.setText("Dear Student,\n\nYour grievance (Ticket ID: #" + ticketId
                    + ") has been successfully submitted and assigned to " + assignedDept
                    + ".\n\nPriority will be assessed and assigned by authorized administrators.\n\nWe will notify you once there is an update.\n\nRegards,\nCampusCare Team");
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("Failed to send email receipt: " + e.getMessage());
        }
    }

    @Async
    public void sendResolutionNotification(String toEmail, Long ticketId, String title, String remarks) {
        if (!mailEnabled) return;
        if (toEmail == null || toEmail.trim().isEmpty())
            return;
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("Ticket Resolved: #" + ticketId + " - " + title);
            message.setText("Dear Student,\n\nYour grievance (Ticket ID: #" + ticketId
                    + ") has been marked as RESOLVED.\n\nAction Taken Remarks: " + remarks
                    + "\n\nPlease login to the dashboard to confirm the resolution or reopen the ticket if necessary.\n\nRegards,\nCampusCare Team");
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("Failed to send resolution email: " + e.getMessage());
        }
    }

    @Async
    public void sendResolverAlert(String toEmail, Grievance grievance) {
        if (!mailEnabled) return;
        if (toEmail == null || toEmail.trim().isEmpty())
            return;
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("URGENT: New Grievance Assigned - #" + grievance.getId());

            StringBuilder body = new StringBuilder();
            body.append("Dear Admin,\n\n");
            body.append("A new grievance has been routed to your department.\n\n");
            body.append("----- TICKET DETAILS -----\n");
            body.append("Ticket ID: #").append(grievance.getId()).append("\n");
            body.append("Title: ").append(grievance.getTitle()).append("\n");
            body.append("Description: ").append(grievance.getDescription()).append("\n");
            body.append("Priority: ").append(grievance.getPriority() != null ? grievance.getPriority() : "UNASSESSED (Review and assign)").append("\n");
            if (grievance.getSlaDeadline() != null) {
                body.append("SLA Target Deadline: ").append(grievance.getSlaDeadline().format(DATE_FORMATTER)).append("\n");
            }

            if (grievance.getGrievanceType() == com.campuscare.model.GrievanceType.HOSTEL) {
                body.append("Hostel Block: ")
                        .append(grievance.getHostelBlock() != null ? grievance.getHostelBlock() : "N/A").append("\n");
                body.append("Room No: ").append(grievance.getRoomNo() != null ? grievance.getRoomNo() : "N/A")
                        .append("\n");
            } else if (grievance.getGrievanceType() == com.campuscare.model.GrievanceType.COLLEGE) {
                body.append("Department: ")
                        .append(grievance.getAcademicDepartment() != null ? grievance.getAcademicDepartment() : "N/A")
                        .append("\n");
                body.append("College Block: ")
                        .append(grievance.getCollegeBlock() != null ? grievance.getCollegeBlock() : "N/A").append("\n");
                body.append("Classroom/Lab: ")
                        .append(grievance.getClassroomOrLab() != null ? grievance.getClassroomOrLab() : "N/A")
                        .append("\n");
            }

            body.append("\n----- STUDENT DETAILS -----\n");
            if (Boolean.TRUE.equals(grievance.getAnonymous())) {
                body.append("Student Name: [HIDDEN FOR ANONYMITY]\n");
                body.append("Phone No: [HIDDEN FOR ANONYMITY]\n");
            } else {
                body.append("Student Name: ")
                        .append(grievance.getStudentName() != null ? grievance.getStudentName() : "N/A").append("\n");
                body.append("Phone No: ").append(grievance.getPhoneNo() != null ? grievance.getPhoneNo() : "N/A")
                        .append("\n");
            }

            body.append("\nLog in to the CampusCare portal to review and assign priority.\n\nRegards,\nCampusCare System");

            message.setText(body.toString());
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("Failed to send resolver alert email: " + e.getMessage());
        }
    }

    @Async
    public void sendAdministrativeGrievanceAlert(String toEmail, Grievance grievance) {
        if (!mailEnabled) return;
        if (toEmail == null || toEmail.trim().isEmpty()) return;
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("CONFIDENTIAL: New Administrative Grievance Filed - #" + grievance.getId());

            StringBuilder body = new StringBuilder();
            body.append("Dear Independent Reviewer,\n\n");
            body.append("A new confidential Administrative Grievance has been filed and routed for independent review.\n\n");
            body.append("----- COMPLAINT OVERVIEW -----\n");
            body.append("Ticket ID: #CC-").append(grievance.getId()).append("\n");
            body.append("Concern Category: ").append(grievance.getConcernCategory() != null ? grievance.getConcernCategory() : grievance.getCategory()).append("\n");
            body.append("Subject: ").append(grievance.getTitle()).append("\n");
            body.append("Department Involved: ").append(grievance.getAdministrativeDepartment() != null ? grievance.getAdministrativeDepartment() : "General Administration").append("\n");
            body.append("Accused Administrator: ").append(grievance.getAccusedAdminName() != null ? grievance.getAccusedAdminName() : "Not specified").append("\n");
            body.append("Designation: ").append(grievance.getAccusedAdminDesignation() != null ? grievance.getAccusedAdminDesignation() : "Not specified").append("\n");
            body.append("Incident Date: ").append(grievance.getIncidentDate() != null ? grievance.getIncidentDate() : "N/A").append("\n");
            body.append("Incident Location: ").append(grievance.getIncidentLocation() != null ? grievance.getIncidentLocation() : "N/A").append("\n\n");

            if (Boolean.TRUE.equals(grievance.getAnonymous())) {
                body.append("Complainant: [CONFIDENTIAL ANONYMOUS SUBMISSION]\n\n");
            } else {
                body.append("Complainant Name: ").append(grievance.getStudentName() != null ? grievance.getStudentName() : "Student").append("\n\n");
            }

            body.append("Please log in to the Independent Reviewer Dashboard to assess priority and commence investigation.\n\n");
            body.append("Regards,\nCampusCare Confidential Grievance System");

            message.setText(body.toString());
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("Failed to send administrative alert email: " + e.getMessage());
        }
    }

    @Async
    public void sendEscalationAlert(String toEmail, Grievance grievance) {
        if (!mailEnabled) return;
        if (toEmail == null || toEmail.trim().isEmpty()) return;
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("[SLA BREACH ALERT] Escalation for Ticket #" + grievance.getId() + " - " + grievance.getTitle());

            StringBuilder body = new StringBuilder();
            body.append("URGENT: SLA BREACH ESCALATION\n");
            body.append("===================================================\n\n");
            body.append("The following ticket has breached its resolution SLA deadline and has been automatically escalated.\n\n");
            body.append("Ticket ID: #CC-").append(grievance.getId()).append("\n");
            body.append("Title: ").append(grievance.getTitle()).append("\n");
            body.append("Department: ").append(grievance.getAssignedDepartment() != null ? grievance.getAssignedDepartment() : grievance.getDepartment()).append("\n");
            body.append("New Escalated Priority: ").append(grievance.getPriority()).append("\n");
            if (grievance.getSlaDeadline() != null) {
                body.append("Original SLA Deadline: ").append(grievance.getSlaDeadline().format(DATE_FORMATTER)).append("\n");
            }
            if (grievance.getEscalatedAt() != null) {
                body.append("Escalated Timestamp: ").append(grievance.getEscalatedAt().format(DATE_FORMATTER)).append("\n");
            }
            body.append("Status: ").append(grievance.getStatus()).append("\n\n");
            body.append("Latest Audit Note:\n");
            body.append(grievance.getResolutionNotes() != null ? grievance.getResolutionNotes() : "N/A").append("\n\n");
            body.append("Please log in to the CampusCare Administrator portal immediately to take corrective measures.\n\n");
            body.append("Regards,\nCampusCare SLA Escalation Engine");

            message.setText(body.toString());
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("Failed to send escalation email: " + e.getMessage());
        }
    }
}
