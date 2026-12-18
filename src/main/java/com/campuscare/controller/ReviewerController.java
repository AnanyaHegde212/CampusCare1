package com.campuscare.controller;

import com.campuscare.model.AppUser;
import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceStatus;
import com.campuscare.model.GrievanceType;
import com.campuscare.model.Priority;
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
@RequestMapping("/reviewer")
public class ReviewerController {

    private final GrievanceService grievanceService;
    private final UserRepository userRepository;

    public ReviewerController(GrievanceService grievanceService, UserRepository userRepository) {
        this.grievanceService = grievanceService;
        this.userRepository = userRepository;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, Authentication auth) {
        AppUser reviewer = userRepository.findByUsername(auth.getName()).orElseThrow();
        
        // Retrieve administrative grievances where this reviewer is NOT the accused administrator
        List<Grievance> grievances = grievanceService.getAdministrativeGrievancesForReviewer(
                reviewer.getUsername(), reviewer.getName()
        );

        long total = grievances.size();
        long unassessed = grievances.stream().filter(Grievance::isUnassessed).count();
        long underInvestigation = grievances.stream().filter(g -> g.getStatus() == GrievanceStatus.UNDER_INVESTIGATION).count();
        long actionTaken = grievances.stream().filter(g -> g.getStatus() == GrievanceStatus.ACTION_TAKEN).count();
        long resolved = grievances.stream().filter(g -> g.getStatus() == GrievanceStatus.RESOLVED).count();

        model.addAttribute("reviewerName", reviewer.getName());
        model.addAttribute("grievances", grievances);
        model.addAttribute("totalCount", total);
        model.addAttribute("unassessedCount", unassessed);
        model.addAttribute("underInvestigationCount", underInvestigation);
        model.addAttribute("actionTakenCount", actionTaken);
        model.addAttribute("resolvedCount", resolved);

        return "reviewer-dashboard";
    }

    @PostMapping("/grievance/priority")
    public String assignPriority(
            @RequestParam Long id,
            @RequestParam Priority priority,
            @RequestParam String reason,
            Authentication auth) {
        AppUser reviewer = userRepository.findByUsername(auth.getName()).orElseThrow();
        Grievance grievance = grievanceService.getGrievanceById(id);

        if (grievance.getGrievanceType() != GrievanceType.ADMINISTRATIVE || !grievance.isReviewerOnly()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Reviewers can manage only reviewer-only Administrative Grievances.");
        }
        if (grievanceService.isAccused(grievance, reviewer.getUsername(), reviewer.getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Reviewers cannot investigate complaints filed against themselves.");
        }

        grievanceService.assignOrUpdatePriority(id, priority, reason, auth.getName());
        return "redirect:/reviewer/dashboard?priorityUpdated";
    }

    @PostMapping("/grievance/workflow")
    public String updateWorkflow(
            @RequestParam Long id,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String studentUpdates,
            @RequestParam(required = false) String investigationNotes,
            @RequestParam(value = "attachment", required = false) MultipartFile attachment,
            Authentication auth) {
        AppUser reviewer = userRepository.findByUsername(auth.getName()).orElseThrow();
        Grievance grievance = grievanceService.getGrievanceById(id);

        if (grievance.getGrievanceType() != GrievanceType.ADMINISTRATIVE || !grievance.isReviewerOnly()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Reviewers can manage only reviewer-only Administrative Grievances.");
        }
        if (grievanceService.isAccused(grievance, reviewer.getUsername(), reviewer.getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Reviewers cannot investigate complaints filed against themselves.");
        }

        grievanceService.updateAdministrativeWorkflow(id, status, studentUpdates, investigationNotes, attachment, auth.getName());
        return "redirect:/reviewer/dashboard?updated";
    }
}
