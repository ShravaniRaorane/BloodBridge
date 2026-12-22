package com.bloodbridge.service;

import com.bloodbridge.dto.PublicUrgentRequestResponse;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.NotificationRepository;
import com.bloodbridge.repository.ProfileRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class PublicServiceTest {

    @Test
    void urgentPublicDataExcludesFlaggedRequestsAndPrivateContactFields() {
        BloodRequestRepository requests = mock(BloodRequestRepository.class);
        BloodRequestService requestService = new BloodRequestService(requests,
                mock(com.bloodbridge.repository.DonorConnectionRepository.class), mock(ProfileRepository.class),
                new NotificationService(mock(NotificationRepository.class)), new DonationCooldownService(90));
        PublicService service = new PublicService(mock(DonorRepository.class), requests, requestService);
        BloodRequest urgent = new BloodRequest(UUID.randomUUID(), UUID.randomUUID(), "Patient Secret", "O+",
                "Public Hospital", "Sensitive street address", "City", "Neighborhood",
                2, "Contact Secret", "5551234567", "critical", java.time.LocalDate.now(),
                "pending", "private notes", true, false);
        when(requests.findByStatusInAndFlaggedFalse(List.of("pending", "matching", "matched")))
                .thenReturn(List.of(urgent));
        when(requests.findByStatusInAndRequiredDateBeforeForUpdate(anyList(), any()))
                .thenReturn(List.of());

        List<PublicUrgentRequestResponse> result = service.urgentRequests();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().hospitalName()).isEqualTo("Public Hospital");
        verify(requests).findByStatusInAndFlaggedFalse(List.of("pending", "matching", "matched"));
        verify(requests, never()).findByStatusIn(anyList());
        assertThat(result.toString()).doesNotContain(
                "Patient Secret", "Contact Secret", "5551234567", "Sensitive", "private notes");
        assertThat(PublicUrgentRequestResponse.class.getRecordComponents())
                .extracting(component -> component.getName())
                .doesNotContain("patientName", "contactPerson", "contactNumber", "hospitalAddress", "phone", "email");
    }

    @Test
    void publicActiveRequestCountExcludesFlaggedRequests() {
        BloodRequestRepository requests = mock(BloodRequestRepository.class);
        DonorRepository donors = mock(DonorRepository.class);
        BloodRequestService requestService = new BloodRequestService(requests,
                mock(com.bloodbridge.repository.DonorConnectionRepository.class), mock(ProfileRepository.class),
                new NotificationService(mock(NotificationRepository.class)), new DonationCooldownService(90));
        PublicService service = new PublicService(donors, requests, requestService);
        when(requests.findByStatusInAndRequiredDateBeforeForUpdate(anyList(), any())).thenReturn(List.of());
        when(requests.countByStatusInAndFlaggedFalse(List.of("pending", "matching", "matched"))).thenReturn(4L);

        service.stats();

        verify(requests).countByStatusInAndFlaggedFalse(List.of("pending", "matching", "matched"));
    }
}
