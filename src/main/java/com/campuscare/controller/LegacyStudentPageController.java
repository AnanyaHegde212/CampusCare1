package com.campuscare.controller;

import com.campuscare.model.AppUser;
import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceType;
import com.campuscare.model.UploadType;
import com.campuscare.repository.UserRepository;
import com.campuscare.service.GrievanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Keeps the original legacy grievance and my-grievances screens working. */
@Controller
public class LegacyStudentPageController {

    private final GrievanceService grievanceService;
    private final UserRepository userRepository;

    public LegacyStudentPageController(GrievanceService grievanceService, UserRepository userRepository) {
        this.grievanceService = grievanceService;
        this.userRepository = userRepository;
    }

    @InitBinder("grievance")
    void restrictLegacyFormBinding(WebDataBinder binder) {
        binder.setAllowedFields("grievanceType", "category", "title", "description");
    }

    @GetMapping("/grievance")
    public String grievanceForm(Model model) {
        model.addAttribute("grievance", new Grievance());
        return "grievance";
    }

    @PostMapping("/grievance")
    public String submitLegacyGrievance(
            @ModelAttribute("grievance") @Valid Grievance grievance,
            BindingResult bindingResult,
            Authentication authentication,
            Model model) {
        if (bindingResult.hasErrors() || grievance.getGrievanceType() == null) {
            if (grievance.getGrievanceType() == null) {
                model.addAttribute("formError", "Please select a grievance type.");
            }
            return "grievance";
        }
        AppUser student = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Student account not found."));
        grievance.setStudentName(student.getName());
        grievance.setEmail(student.getEmail());
        grievance.setSubmittedBy(authentication.getName());
        grievance.setStatus(null);
        grievance.setPriority(null);
        grievance.setAssignedDepartment(null);
        grievance.setDepartment(null);
        grievance.setEscalated(false);
        // This legacy form has no reviewer-only checkbox; general Admin Complaints
        // submitted through it must therefore enter the common department queue.
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE) {
            grievance.setReviewerOnly(false);
        }
        grievanceService.submitGrievanceWithAttachment(grievance, authentication.getName(), null, UploadType.STUDENT_EVIDENCE);
        return "redirect:/student/dashboard?success";
    }

    @GetMapping("/my-grievances")
    public String myGrievances(Model model, Authentication authentication) {
        List<Grievance> records = grievanceService.getGrievancesByStudent(authentication.getName());
        model.addAttribute("grievances", records);
        return "my-grievances";
    }
}
