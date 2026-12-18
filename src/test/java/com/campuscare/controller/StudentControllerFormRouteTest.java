package com.campuscare.controller;

import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceType;
import com.campuscare.repository.UserRepository;
import com.campuscare.service.GrievanceService;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

class StudentControllerFormRouteTest {

    private final StudentController controller = new StudentController(
            mock(GrievanceService.class), mock(UserRepository.class));

    @Test
    void fileGrievanceRouteReturnsFormAndInitialisesModel() {
        ExtendedModelMap model = new ExtendedModelMap();

        String view = controller.fileGrievanceForm(null, model);

        assertEquals("student-file-grievance", view);
        Grievance grievance = (Grievance) model.getAttribute("grievance");
        assertNotNull(grievance);
        assertFalse(grievance.isReviewerOnly());
    }

    @Test
    void fileGrievanceRouteAcceptsAValidTypeQueryParameter() {
        ExtendedModelMap model = new ExtendedModelMap();

        String view = controller.fileGrievanceForm("COLLEGE", model);

        assertEquals("student-file-grievance", view);
        Grievance grievance = (Grievance) model.getAttribute("grievance");
        assertNotNull(grievance);
        assertEquals(GrievanceType.COLLEGE, grievance.getGrievanceType());
    }

    @Test
    void invalidTypeQueryParameterFallsBackToUnselectedForm() {
        ExtendedModelMap model = new ExtendedModelMap();

        String view = controller.fileGrievanceForm("NOT_A_TYPE", model);

        assertEquals("student-file-grievance", view);
        Grievance grievance = (Grievance) model.getAttribute("grievance");
        assertNotNull(grievance);
        assertEquals(null, grievance.getGrievanceType());
    }
}
