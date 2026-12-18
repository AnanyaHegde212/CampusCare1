package com.campuscare.controller;

import com.campuscare.model.AppUser;
import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceStatus;
import com.campuscare.model.GrievanceType;
import com.campuscare.repository.UserRepository;
import com.campuscare.service.GrievanceService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class HomeController {

    private final GrievanceService grievanceService;
    private final UserRepository userRepository;

    public HomeController(GrievanceService grievanceService, UserRepository userRepository) {
        this.grievanceService = grievanceService;
        this.userRepository = userRepository;
    }

    @GetMapping("/")
    public String index(Model model, Authentication auth) {
        model.addAttribute("grievances", java.util.Collections.emptyList());
        model.addAttribute("totalSubmitted", 0L);
        model.addAttribute("inProgressCount", 0L);
        model.addAttribute("awaitingVerificationCount", 0L);
        model.addAttribute("resolvedCount", 0L);
        model.addAttribute("studentName", "Student");

        if (auth != null && auth.isAuthenticated() && !auth.getName().equals("anonymousUser")) {
            boolean isStudent = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_STUDENT"));
            
            if (isStudent) {
                userRepository.findByUsername(auth.getName()).ifPresent(student -> {
                    model.addAttribute("studentName", student.getName());
                });

                List<Grievance> grievances = grievanceService.getGrievancesByStudent(auth.getName());
                
                long inProgressCount = grievances.stream()
                    .filter(g -> g.getStatus() == GrievanceStatus.IN_PROGRESS || g.getStatus() == GrievanceStatus.ASSIGNED || g.getStatus() == GrievanceStatus.ESCALATED || g.getStatus() == GrievanceStatus.UNDER_INVESTIGATION || g.getStatus() == GrievanceStatus.ACTION_TAKEN)
                    .count();
                    
                long awaitingCount = grievances.stream()
                    .filter(g -> g.getStatus() == GrievanceStatus.AWAITING_VERIFICATION)
                    .count();
                    
                long resolvedCount = grievances.stream()
                    .filter(g -> g.getStatus() == GrievanceStatus.RESOLVED)
                    .count();
                    
                model.addAttribute("grievances", grievances);
                model.addAttribute("totalSubmitted", grievances.size());
                model.addAttribute("inProgressCount", inProgressCount);
                model.addAttribute("awaitingVerificationCount", awaitingCount);
                model.addAttribute("resolvedCount", resolvedCount);
            }
        }
        return "index";
    }

    @GetMapping("/track")
    public String trackTicket(@RequestParam(required = false) String ticketId, Model model, Authentication auth) {
        if (ticketId == null || ticketId.trim().isEmpty()) {
            return "track-ticket";
        }
        try {
            String numericPart = ticketId.replaceAll("[^0-9]", "");
            if (numericPart.isEmpty()) {
                throw new IllegalArgumentException("Invalid Ticket ID format.");
            }
            Long id = Long.parseLong(numericPart);
            Grievance ticket = grievanceService.getGrievanceById(id);

            if (!canViewGrievance(ticket, auth)) {
                model.addAttribute("error", "Access restricted: this grievance is not available to your account.");
                return "track-ticket";
            }

            model.addAttribute("ticket", ticket);
        } catch (Exception e) {
            model.addAttribute("error", "Ticket not found or invalid format. Please use 'CC-1024' or just '1024'.");
        }
        return "track-ticket";
    }
    /**
     * Compatibility endpoint for the existing track-grievance page and links.
     * The newer /track endpoint remains unchanged.
     */
    @GetMapping("/track-grievance")
    public String trackLegacyGrievance(@RequestParam(required = false) Long id,
                                       Model model,
                                       Authentication auth) {
        model.addAttribute("statusHistory", java.util.Collections.emptyList());
        if (id == null) {
            return "track-grievance";
        }

        try {
            Grievance grievance = grievanceService.getGrievanceById(id);
            if (!canViewGrievance(grievance, auth)) {
                model.addAttribute("error", "Access restricted: this grievance is not available to your account.");
                return "track-grievance";
            }
            model.addAttribute("grievance", grievance);
            model.addAttribute("statusHistory", grievanceService.getStatusHistory(id));
        } catch (Exception e) {
            model.addAttribute("error", "Grievance not found. Please check the ID and try again.");
        }
        return "track-grievance";
    }

    /**
     * Public tracking links must not become a side door around department scoping.
     * Students retain the existing tracking flow; department admins are checked
     * against their immutable database assignment for ordinary tickets.
     */
    private boolean canViewGrievance(Grievance grievance, Authentication auth) {
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE) {
            return canViewAdministrativeGrievance(grievance, auth);
        }
        boolean isDepartmentAdmin = auth != null && auth.isAuthenticated()
                && auth.getAuthorities().stream().anyMatch(a -> "ROLE_DEPT_ADMIN".equals(a.getAuthority()));
        if (!isDepartmentAdmin) {
            return true;
        }
        AppUser admin = userRepository.findByUsername(auth.getName()).orElse(null);
        try {
            grievanceService.assertDepartmentAdminCanAccess(admin, grievance);
            return true;
        } catch (org.springframework.security.access.AccessDeniedException denied) {
            return false;
        }
    }


    private boolean canViewAdministrativeGrievance(Grievance grievance, Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return false;
        }
        AppUser currentUser = userRepository.findByUsername(auth.getName()).orElse(null);
        String fullName = currentUser != null ? currentUser.getName() : "";
        if (grievanceService.isAccused(grievance, auth.getName(), fullName)) {
            return false;
        }
        boolean isStudent = auth.getAuthorities().stream().anyMatch(a -> "ROLE_STUDENT".equals(a.getAuthority()));
        if (isStudent) {
            return grievance.getSubmittedBy() != null
                    && grievance.getSubmittedBy().equalsIgnoreCase(auth.getName());
        }
        boolean isReviewer = auth.getAuthorities().stream().anyMatch(a -> "ROLE_INDEPENDENT_REVIEWER".equals(a.getAuthority()));
        if (grievance.isReviewerOnly()) {
            return isReviewer;
        }
        boolean isDepartmentAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DEPT_ADMIN".equals(a.getAuthority()));
        return isDepartmentAdmin && currentUser != null && isConfiguredDepartmentAdmin(currentUser);
    }

    private boolean isConfiguredDepartmentAdmin(AppUser user) {
        if (!"ROLE_DEPT_ADMIN".equals(user.getRole()) || user.getDepartment() == null) {
            return false;
        }
        if (user.getDepartment() == com.campuscare.model.Department.ACADEMICS) {
            return user.getAcademicDepartment() != null;
        }
        return user.getAcademicDepartment() == null;
    }

}

