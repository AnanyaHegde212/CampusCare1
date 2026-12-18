package com.campuscare.controller;

import com.campuscare.model.AcademicDepartment;
import com.campuscare.model.AppUser;
import com.campuscare.model.Department;
import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceType;
import com.campuscare.repository.UserRepository;
import com.campuscare.service.GrievanceService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminDashboardAuthorizationTest {

    @Test
    void superAdminCannotOpenHostelOrCollegeOperationsDashboards() {
        AdminController controller = new AdminController(mock(GrievanceService.class), mock(UserRepository.class));
        var authentication = new UsernamePasswordAuthenticationToken(
                "root-admin", "ignored", List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));

        ResponseStatusException hostelDenied = assertThrows(ResponseStatusException.class,
                () -> controller.hostelDashboard(new ExtendedModelMap(), authentication));
        ResponseStatusException collegeDenied = assertThrows(ResponseStatusException.class,
                () -> controller.collegeDashboard(new ExtendedModelMap(), authentication));

        assertEquals(HttpStatus.FORBIDDEN, hostelDenied.getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, collegeDenied.getStatusCode());
    }

    @Test
    void studentCannotOpenHostelOrCollegeOperationsDashboards() {
        AdminController controller = new AdminController(mock(GrievanceService.class), mock(UserRepository.class));
        var authentication = new UsernamePasswordAuthenticationToken(
                "student-one", "ignored", List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));

        ResponseStatusException hostelDenied = assertThrows(ResponseStatusException.class,
                () -> controller.hostelDashboard(new ExtendedModelMap(), authentication));
        ResponseStatusException collegeDenied = assertThrows(ResponseStatusException.class,
                () -> controller.collegeDashboard(new ExtendedModelMap(), authentication));

        assertEquals(HttpStatus.FORBIDDEN, hostelDenied.getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, collegeDenied.getStatusCode());
    }

    @Test
    void departmentAdminCannotUsePublicTrackingUrlToViewAnotherDepartmentTicket() {
        GrievanceService grievanceService = mock(GrievanceService.class);
        UserRepository userRepository = mock(UserRepository.class);
        HomeController controller = new HomeController(grievanceService, userRepository);

        AppUser cseAdmin = new AppUser();
        cseAdmin.setUsername("cse-admin");
        cseAdmin.setName("CSE Admin");
        cseAdmin.setRole("ROLE_DEPT_ADMIN");
        cseAdmin.setDepartment(Department.ACADEMICS);
        cseAdmin.setAcademicDepartment(AcademicDepartment.CSE);

        Grievance iseTicket = new Grievance();
        iseTicket.setId(123L);
        iseTicket.setGrievanceType(GrievanceType.COLLEGE);
        iseTicket.setAcademicDepartment("ISE");

        when(grievanceService.getGrievanceById(123L)).thenReturn(iseTicket);
        when(userRepository.findByUsername("cse-admin")).thenReturn(java.util.Optional.of(cseAdmin));
        doThrow(new org.springframework.security.access.AccessDeniedException("wrong department"))
                .when(grievanceService).assertDepartmentAdminCanAccess(cseAdmin, iseTicket);

        var authentication = new UsernamePasswordAuthenticationToken(
                "cse-admin", "ignored", List.of(new SimpleGrantedAuthority("ROLE_DEPT_ADMIN")));
        ExtendedModelMap model = new ExtendedModelMap();

        assertEquals("track-ticket", controller.trackTicket("CC-123", model, authentication));
        assertEquals("Access restricted: this grievance is not available to your account.", model.get("error"));
        verify(grievanceService).assertDepartmentAdminCanAccess(cseAdmin, iseTicket);
    }
}
