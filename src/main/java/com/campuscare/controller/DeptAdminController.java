package com.campuscare.controller;

import com.campuscare.model.AppUser;
import com.campuscare.model.Department;
import com.campuscare.model.Grievance;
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

@Controller
@RequestMapping("/dept-admin")
public class DeptAdminController {

    private final GrievanceService grievanceService;
    private final UserRepository userRepository;

    public DeptAdminController(GrievanceService grievanceService, UserRepository userRepository) {
        this.grievanceService = grievanceService;
        this.userRepository = userRepository;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, Authentication auth) {
        AppUser adminUser = getDepartmentAdmin(auth);
        model.addAttribute("grievances", grievanceService.getGrievancesForDepartmentAdmin(adminUser));
        model.addAttribute("adminDepartment", adminUser.getDepartment());
        model.addAttribute("adminUsername", adminUser.getUsername());
        return "dept-admin-dashboard";
    }

    @PostMapping("/grievance/priority")
    public String assignPriority(@RequestParam Long id,
                                 @RequestParam Priority priority,
                                 @RequestParam String reason,
                                 Authentication auth) {
        Grievance grievance = grievanceService.getGrievanceById(id);
        ensureDepartmentOwnership(auth, grievance);
        grievanceService.assignOrUpdatePriority(id, priority, reason, auth.getName());
        return "redirect:/dept-admin/dashboard?priorityUpdated";
    }

    @PostMapping("/verify/{id}")
    public String markAwaitingVerification(@PathVariable Long id,
                                           @RequestParam String resolutionNotes,
                                           @RequestParam(value = "attachment", required = false) MultipartFile attachment,
                                           @RequestParam(value = "file", required = false) MultipartFile file,
                                           Authentication auth) {
        Grievance grievance = grievanceService.getGrievanceById(id);
        ensureDepartmentOwnership(auth, grievance);
        MultipartFile uploadFile = (attachment != null && !attachment.isEmpty()) ? attachment : file;
        grievanceService.markAsAwaitingVerificationWithAttachment(id, resolutionNotes, uploadFile,
                UploadType.RESOLVER_PROOF, auth.getName());
        return "redirect:/dept-admin/dashboard?updated";
    }

    private AppUser getDepartmentAdmin(Authentication auth) {
        if (auth == null || !hasRole(auth, "ROLE_DEPT_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Department administrator access required.");
        }
        AppUser user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator account not found."));
        if (user.getDepartment() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account has no department assigned. Contact the Super Admin.");
        }
        if (user.getDepartment() == Department.ACADEMICS && user.getAcademicDepartment() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account has no academic department assigned. Contact the Super Admin.");
        }
        if (user.getDepartment() != Department.ACADEMICS && user.getAcademicDepartment() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only academic administrator accounts can have an academic department assignment.");
        }
        return user;
    }

    private void ensureDepartmentOwnership(Authentication auth, Grievance grievance) {
        AppUser admin = getDepartmentAdmin(auth);
        grievanceService.assertDepartmentAdminCanAccess(admin, grievance);
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> role.equals(a.getAuthority()));
    }
}
