package com.campuscare.controller;

import com.campuscare.dto.AdminActionHistoryItem;
import com.campuscare.model.Grievance;
import com.campuscare.service.GrievanceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/super-admin")
public class SuperAdminController {

    private final GrievanceService grievanceService;

    public SuperAdminController(GrievanceService grievanceService) {
        this.grievanceService = grievanceService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        // Preserve the existing rule: confidential/reviewer-only and administrative
        // complaints are not included in the ordinary Super Admin institution queue.
        List<Grievance> grievances = grievanceService.getGrievancesForSuperAdmin();
        Map<Long, List<AdminActionHistoryItem>> historyByGrievance = new LinkedHashMap<>();
        Map<Long, AdminActionHistoryItem> latestActionByGrievance = new LinkedHashMap<>();

        for (Grievance grievance : grievances) {
            List<AdminActionHistoryItem> history = new ArrayList<>(
                    grievanceService.getAdminActionHistory(grievance.getId()));
            if (!history.isEmpty()) {
                latestActionByGrievance.put(grievance.getId(), history.get(history.size() - 1));
                // Render the newest activity first while retaining chronological data in the service.
                Collections.reverse(history);
            }
            historyByGrievance.put(grievance.getId(), history);
        }

        model.addAttribute("grievances", grievances);
        model.addAttribute("adminActionHistoryByGrievance", historyByGrievance);
        model.addAttribute("latestAdminActionByGrievance", latestActionByGrievance);
        return "super-admin-dashboard";
    }
}
