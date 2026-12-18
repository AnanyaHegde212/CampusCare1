package com.campuscare.controller;

import com.campuscare.model.AppUser;
import com.campuscare.model.Department;
import com.campuscare.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class DashboardController {

    private final UserRepository userRepository;

    public DashboardController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/dashboard")
    public String dashboardRedirect(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return "redirect:/login";
        }

        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String role = authority.getAuthority();
            if ("ROLE_STUDENT".equals(role)) return "redirect:/student/dashboard";
            if ("ROLE_SUPER_ADMIN".equals(role)) return "redirect:/super-admin/dashboard";
            if ("ROLE_INDEPENDENT_REVIEWER".equals(role)) return "redirect:/reviewer/dashboard";
            if ("ROLE_DEPT_ADMIN".equals(role)) {
                AppUser user = userRepository.findByUsername(authentication.getName())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Account profile not found."));
                Department department = user.getDepartment();
                if (department == Department.HOSTEL && user.getAcademicDepartment() == null) {
                    return "redirect:/admin/hostel/dashboard";
                }
                if (department == Department.ACADEMICS && user.getAcademicDepartment() != null) {
                    return "redirect:/admin/college/dashboard";
                }
                if (department == Department.ACADEMICS || department == null) {
                    return "redirect:/login?error=department-not-assigned";
                }
                if (user.getAcademicDepartment() != null) {
                    return "redirect:/login?error=department-not-assigned";
                }
                return "redirect:/dept-admin/dashboard";
            }
        }
        return "redirect:/login?error";
    }

    /** Compatibility route for earlier admin navigation links. */
    @GetMapping("/admin/dashboard")
    public String legacyAdminDashboard(Authentication authentication) {
        return dashboardRedirect(authentication);
    }
}
