package com.campuscare.service;

import com.campuscare.model.Grievance;
import com.campuscare.model.GrievanceStatus;
import com.campuscare.model.GrievanceStatusHistory;
import com.campuscare.model.GrievanceType;
import com.campuscare.model.UploadType;
import com.campuscare.repository.GrievanceRepository;
import com.campuscare.repository.GrievanceStatusHistoryRepository;
import com.campuscare.repository.PriorityAuditLogRepository;
import com.campuscare.repository.ResolverRepository;
import com.campuscare.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GrievanceStatusHistoryTest {

    private GrievanceRepository grievanceRepository;
    private GrievanceStatusHistoryRepository historyRepository;
    private GrievanceService grievanceService;

    @BeforeEach
    void setUp() {
        grievanceRepository = mock(GrievanceRepository.class);
        historyRepository = mock(GrievanceStatusHistoryRepository.class);
        grievanceService = new GrievanceService(
                grievanceRepository,
                mock(EmailService.class),
                mock(NotificationService.class),
                mock(ResolverRepository.class),
                mock(FileStorageService.class),
                mock(PriorityAuditLogRepository.class),
                mock(UserRepository.class),
                historyRepository
        );
    }

    @Test
    void recordsInitialPendingStatusWhenStudentSubmits() {
        Grievance input = new Grievance();
        input.setTitle("Hostel water issue");
        input.setDescription("Water supply is not available in the hostel block.");
        input.setGrievanceType(GrievanceType.HOSTEL);
        when(grievanceRepository.save(any(Grievance.class))).thenAnswer(invocation -> {
            Grievance saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        grievanceService.submitGrievance(input, "student-one");

        verify(historyRepository).save(any(GrievanceStatusHistory.class));
    }

    @Test
    void recordsStatusTransitionWhenAdminUpdatesTicket() {
        Grievance existing = new Grievance();
        existing.setId(101L);
        existing.setGrievanceType(GrievanceType.COLLEGE);
        existing.setStatus(GrievanceStatus.PENDING);
        when(grievanceRepository.findById(101L)).thenReturn(Optional.of(existing));
        when(grievanceRepository.save(any(Grievance.class))).thenAnswer(invocation -> invocation.getArgument(0));

        grievanceService.updateStatusWithAttachment(
                101L, "IN_PROGRESS", "The department has started work.", null,
                UploadType.RESOLVER_PROOF, "cse-admin");

        ArgumentCaptor<GrievanceStatusHistory> historyCaptor = ArgumentCaptor.forClass(GrievanceStatusHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        assertEquals("cse-admin", historyCaptor.getValue().getUpdatedBy());
        assertEquals(GrievanceStatus.IN_PROGRESS, existing.getStatus());
    }
}
