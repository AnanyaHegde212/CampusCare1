package com.campuscare.controller;

import com.campuscare.model.AppUser;
import com.campuscare.model.Department;
import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceStatus;
import com.campuscare.model.GrievanceType;
import com.campuscare.model.Priority;
import com.campuscare.model.UploadType;
import com.campuscare.repository.UserRepository;
import com.campuscare.service.GrievanceService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final GrievanceService grievanceService;
    private final UserRepository userRepository;

    public AdminController(GrievanceService grievanceService, UserRepository userRepository) {
        this.grievanceService = grievanceService;
        this.userRepository = userRepository;
    }

    @GetMapping("/hostel/dashboard")
    public String hostelDashboard(Model model, Authentication auth) {
        AppUser admin = requireDepartmentAccess(auth, "HOSTEL");
        addDashboardData(model, grievanceService.getHostelGrievancesForAdmin(admin));
        model.addAttribute("adminDepartment", "HOSTEL");
        model.addAttribute("adminUsername", admin.getUsername());
        return "admin-hostel-dashboard";
    }

    @GetMapping("/college/dashboard")
    public String collegeDashboard(Model model, Authentication auth) {
        AppUser admin = requireDepartmentAccess(auth, "COLLEGE");
        addDashboardData(model, grievanceService.getCollegeGrievancesForAdmin(admin));
        model.addAttribute("adminDepartment", admin.getAcademicDepartment());
        model.addAttribute("adminUsername", admin.getUsername());
        model.addAttribute("academicDepartments", com.campuscare.model.AcademicDepartment.values());
        return "admin-college-dashboard";
    }

    @PostMapping("/grievance/priority")
    public String assignOrChangePriority(
            @RequestParam Long id,
            @RequestParam Priority priority,
            @RequestParam String reason,
            @RequestParam String sourceDept,
            Authentication auth) {
        String dept = normalizeSource(sourceDept);
        AppUser admin = requireDepartmentAccess(auth, dept);
        Grievance grievance = grievanceService.getGrievanceById(id);
        grievanceService.assertDepartmentAdminCanAccess(admin, grievance);
        grievanceService.assignOrUpdatePriority(id, priority, reason, auth.getName());
        return dept.equals("HOSTEL")
                ? "redirect:/admin/hostel/dashboard?priorityUpdated"
                : "redirect:/admin/college/dashboard?priorityUpdated";
    }

    @PostMapping("/grievance/update")
    public String updateGrievanceStatus(
            @RequestParam Long id,
            @RequestParam String status,
            @RequestParam String actionTakenRemarks,
            @RequestParam String sourceDept,
            @RequestParam(value = "attachment", required = false) MultipartFile attachment,
            @RequestParam(value = "file", required = false) MultipartFile file,
            Authentication auth) {
        String dept = normalizeSource(sourceDept);
        AppUser admin = requireDepartmentAccess(auth, dept);
        Grievance grievance = grievanceService.getGrievanceById(id);
        grievanceService.assertDepartmentAdminCanAccess(admin, grievance);
        GrievanceStatus requestedStatus;
        try {
            requestedStatus = GrievanceStatus.valueOf(status == null ? "" : status.trim().toUpperCase(Locale.ROOT).replace(' ', '_'));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid grievance status.");
        }
        if (requestedStatus != GrievanceStatus.IN_PROGRESS && requestedStatus != GrievanceStatus.RESOLVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose In Progress or Resolved.");
        }
        if (actionTakenRemarks == null || actionTakenRemarks.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action taken remarks are required.");
        }
        MultipartFile uploadFile = (attachment != null && !attachment.isEmpty()) ? attachment : file;
        grievanceService.updateStatusWithAttachment(id, requestedStatus.name(), actionTakenRemarks,
                uploadFile, UploadType.RESOLVER_PROOF, auth.getName());
        return dept.equals("HOSTEL")
                ? "redirect:/admin/hostel/dashboard?success"
                : "redirect:/admin/college/dashboard?success";
    }

    /** Legacy all-ticket screen, restricted by SecurityConfig to Super Admins. */
    @GetMapping("/grievances")
    public String allGrievances(@RequestParam(required = false) String keyword,
                                @RequestParam(required = false) String status,
                                Model model,
                                Authentication auth) {
        requireSuperAdmin(auth);
        List<Grievance> results = grievanceService.getGrievancesForSuperAdmin();
        String search = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        if (!search.isEmpty()) {
            results = results.stream().filter(g -> contains(g.getTitle(), search)
                    || contains(g.getStudentName(), search)
                    || contains(g.getUsn(), search)).toList();
        }
        String normalizedStatus = normalizeLegacyStatus(status);
        if (normalizedStatus != null && !normalizedStatus.equals("ALL")) {
            results = results.stream().filter(g -> g.getStatus() != null
                    && g.getStatus().name().equals(normalizedStatus)).toList();
        }
        model.addAttribute("grievances", results);
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        model.addAttribute("selectedStatus", normalizedStatus == null ? "ALL" : normalizedStatus);
        return "admin-grievances";
    }

    @PostMapping("/update-status")
    public String updateLegacyStatus(@RequestParam Long id,
                                     @RequestParam String status,
                                     Authentication auth) {
        requireSuperAdmin(auth);
        Grievance grievance = grievanceService.getGrievanceById(id);
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Administrative grievances are handled through the reviewer or department-admin workflow.");
        }
        GrievanceStatus newStatus;
        try {
            newStatus = GrievanceStatus.valueOf(normalizeLegacyStatus(status));
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid grievance status.");
        }
        grievanceService.updateStatus(id, newStatus.name(), "Status updated by Super Admin.", auth.getName());
        return "redirect:/admin/grievances?updated";
    }

    private void addDashboardData(Model model, List<Grievance> tickets) {
        long inProgress = tickets.stream().filter(g -> g.getStatus() == GrievanceStatus.IN_PROGRESS
                || g.getStatus() == GrievanceStatus.ASSIGNED
                || g.getStatus() == GrievanceStatus.ESCALATED
                || g.getStatus() == GrievanceStatus.AWAITING_VERIFICATION).count();
        long resolved = tickets.stream().filter(g -> g.getStatus() == GrievanceStatus.RESOLVED).count();
        long unassessed = tickets.stream().filter(Grievance::isUnassessed).count();
        model.addAttribute("tickets", tickets);
        model.addAttribute("totalTickets", tickets.size());
        model.addAttribute("inProgressCount", inProgress);
        model.addAttribute("resolvedCount", resolved);
        model.addAttribute("unassessedCount", unassessed);
    }

    private AppUser requireDepartmentAccess(Authentication auth, String requestedDepartment) {
        if (auth == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        // Super Admin intentionally has no access to either operational admin dashboard.
        if (hasRole(auth, "ROLE_SUPER_ADMIN") || !hasRole(auth, "ROLE_DEPT_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Department administrator access is required for this dashboard.");
        }
        AppUser user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator account not found."));

        boolean allowed;
        if ("HOSTEL".equals(requestedDepartment)) {
            allowed = user.getDepartment() == Department.HOSTEL && user.getAcademicDepartment() == null;
        } else {
            allowed = user.getDepartment() == Department.ACADEMICS && user.getAcademicDepartment() != null;
        }
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Your account is not assigned to this department dashboard.");
        }
        return user;
    }

    private String normalizeSource(String source) {
        if (source == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department is required.");
        String normalized = source.trim().toUpperCase(Locale.ROOT);
        if (!normalized.equals("HOSTEL") && !normalized.equals("COLLEGE")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid department.");
        }
        return normalized;
    }

    private void requireSuperAdmin(Authentication auth) {
        if (!hasRole(auth, "ROLE_SUPER_ADMIN")) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> role.equals(a.getAuthority()));
    }

    private boolean contains(String value, String search) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(search);
    }

    private String normalizeLegacyStatus(String status) {
        if (status == null || status.isBlank()) return null;
        String normalized = status.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        if (normalized.equals("ALL")) return "ALL";
        return normalized;
    }
}
