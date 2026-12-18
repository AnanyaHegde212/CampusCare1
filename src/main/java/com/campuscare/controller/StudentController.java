package com.campuscare.controller;

import com.campuscare.model.AppUser;
import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceStatus;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/student")
public class StudentController {

    private final GrievanceService grievanceService;
    private final UserRepository userRepository;

    public StudentController(GrievanceService grievanceService, UserRepository userRepository) {
        this.grievanceService = grievanceService;
        this.userRepository = userRepository;
    }

    @InitBinder("grievance")
    void restrictGrievanceBinding(WebDataBinder binder) {
        binder.setAllowedFields(
                "grievanceType", "category", "title", "description", "email", "phoneNo", "anonymous",
                "usn", "hostelBlock", "roomNo", "academicDepartment", "collegeBlock", "classroomOrLab",
                "accusedAdminName", "accusedAdminDesignation", "administrativeDepartment", "concernCategory",
                "incidentDate", "incidentLocation", "reviewerOnly"
        );
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, Authentication auth) {
        AppUser student = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Student account not found."));
        List<Grievance> myTickets = grievanceService.getGrievancesByStudent(auth.getName());
        myTickets.sort((a, b) -> {
            if (a.getCreatedAt() == null || b.getCreatedAt() == null) return 0;
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });

        long pendingCount = myTickets.stream().filter(g -> g.getStatus() == GrievanceStatus.PENDING).count();
        long inProgressCount = myTickets.stream().filter(g -> g.getStatus() == GrievanceStatus.IN_PROGRESS
                || g.getStatus() == GrievanceStatus.ASSIGNED
                || g.getStatus() == GrievanceStatus.ESCALATED
                || g.getStatus() == GrievanceStatus.AWAITING_VERIFICATION
                || g.getStatus() == GrievanceStatus.UNDER_INVESTIGATION
                || g.getStatus() == GrievanceStatus.ACTION_TAKEN).count();
        long resolvedCount = myTickets.stream().filter(g -> g.getStatus() == GrievanceStatus.RESOLVED).count();

        model.addAttribute("studentName", student.getName());
        model.addAttribute("totalCount", myTickets.size());
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("inProgressCount", inProgressCount);
        model.addAttribute("resolvedCount", resolvedCount);
        model.addAttribute("myTickets", myTickets);
        return "student-dashboard";
    }

    @GetMapping("/file-grievance")
    public String fileGrievanceForm(@RequestParam(required = false) String type, Model model) {
        Grievance grievance = new Grievance();
        // General administrative complaints are shared with department admins by default.
        // Students may still explicitly opt into the existing reviewer-only workflow.
        grievance.setReviewerOnly(false);
        if (type != null) {
            try {
                grievance.setGrievanceType(GrievanceType.valueOf(type.toUpperCase()));
            } catch (IllegalArgumentException ignored) {
                // Invalid query parameters do not alter the form's default selection.
            }
        }
        model.addAttribute("grievance", grievance);
        return "student-file-grievance";
    }

    @PostMapping("/file-grievance")
    public String submitGrievance(
            @ModelAttribute("grievance") @Valid Grievance grievance,
            BindingResult bindingResult,
            @RequestParam(value = "attachment", required = false) MultipartFile attachment,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "adminConcernBlock", required = false) String adminConcernBlock,
            @RequestParam(value = "adminConcernRoom", required = false) String adminConcernRoom,
            Authentication auth,
            Model model,
            RedirectAttributes redirectAttributes) {
        // These separately named request parameters avoid duplicate form bindings
        // with the Hostel and College sections, which reuse the same entity fields.
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE) {
            grievance.setCollegeBlock(normalizeLocation(adminConcernBlock));
            grievance.setRoomNo(normalizeLocation(adminConcernRoom));
            if (adminConcernBlock != null && adminConcernBlock.trim().length() > 100) {
                bindingResult.rejectValue("collegeBlock", "Size", "Block / building name cannot exceed 100 characters.");
            }
            if (adminConcernRoom != null && adminConcernRoom.trim().length() > 50) {
                bindingResult.rejectValue("roomNo", "Size", "Room / lab number cannot exceed 50 characters.");
            }
        }
        if (bindingResult.hasErrors()) {
            model.addAttribute("grievance", grievance);
            return "student-file-grievance";
        }
        if (grievance.getGrievanceType() == null) {
            model.addAttribute("error", "Please select a grievance type.");
            model.addAttribute("grievance", grievance);
            return "student-file-grievance";
        }
        try {
            AppUser student = findStudent(auth);
            prepareStudentSubmission(grievance, student);
            MultipartFile uploadFile = (attachment != null && !attachment.isEmpty()) ? attachment : file;
            grievanceService.submitGrievanceWithAttachment(grievance, auth.getName(), uploadFile, UploadType.STUDENT_EVIDENCE);
            return "redirect:/student/dashboard?success";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Unable to submit the grievance. Check the form and uploaded file, then try again.");
            return "redirect:/student/file-grievance?error";
        }
    }

    @PostMapping("/resolve/{id}")
    public String resolveTicket(@PathVariable Long id, Authentication auth) {
        Grievance grievance = requireOwnedGrievance(id, auth);
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE && grievance.isReviewerOnly()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Confidential administrative grievances are resolved through the independent reviewer workflow.");
        }
        if (grievance.getStatus() != GrievanceStatus.AWAITING_VERIFICATION) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This grievance is not awaiting student verification.");
        }
        grievanceService.resolveGrievance(id, "STUDENT:" + auth.getName());
        return "redirect:/student/dashboard?resolved";
    }

    @PostMapping("/reopen/{id}")
    public String reopenTicket(@PathVariable Long id, @RequestParam String feedback, Authentication auth) {
        Grievance grievance = requireOwnedGrievance(id, auth);
        if (feedback == null || feedback.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide feedback before reopening the ticket.");
        }
        if (grievance.getStatus() != GrievanceStatus.RESOLVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only resolved grievances can be reopened.");
        }
        grievanceService.reopenGrievance(id, feedback.trim(), "STUDENT:" + auth.getName());
        return "redirect:/student/dashboard?reopened";
    }

    private AppUser findStudent(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in to submit a grievance.");
        }
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Student account not found."));
    }

    private String normalizeLocation(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private void prepareStudentSubmission(Grievance grievance, AppUser student) {
        grievance.setStudentName(student.getName());
        if (grievance.getEmail() == null || grievance.getEmail().isBlank()) {
            grievance.setEmail(student.getEmail());
        }
        // A student cannot supply internal workflow, ownership, assignment, or priority fields.
        grievance.setSubmittedBy(null);
        grievance.setAssignedDepartment(null);
        grievance.setDepartment(null);
        grievance.setPriority(null);
        grievance.setStatus(null);
        grievance.setSlaDeadline(null);
        grievance.setAssignedReviewer(null);
        grievance.setInvestigationNotes(null);
        grievance.setEscalated(false);
        grievance.setResolvedAt(null);
        if (grievance.getGrievanceType() == GrievanceType.ADMINISTRATIVE
                && (grievance.getConcernCategory() == null || grievance.getConcernCategory().isBlank())) {
            grievance.setConcernCategory(grievance.getCategory());
        }
    }

    private Grievance requireOwnedGrievance(Long id, Authentication auth) {
        Grievance grievance = grievanceService.getGrievanceById(id);
        if (auth == null || grievance.getSubmittedBy() == null
                || !grievance.getSubmittedBy().equalsIgnoreCase(auth.getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only change a grievance that you submitted.");
        }
        return grievance;
    }
}
