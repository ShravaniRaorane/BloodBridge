package com.bloodbridge.service;

import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.DonorConnection;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.security.AuthUser;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DonationHistoryServiceTest {

    private final DonorRepository donorRepository = mock(DonorRepository.class);
    private final DonorConnectionRepository connectionRepository = mock(DonorConnectionRepository.class);
    private final BloodRequestRepository requestRepository = mock(BloodRequestRepository.class);
    private final DonationHistoryService service = new DonationHistoryService(donorRepository,
            connectionRepository, requestRepository, new DonationCooldownService(90));

    @Test
    void historyContainsOnlyCompletedDonationFieldsAndNeverPatientOrRequesterDetails() {
        UUID userId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        Donor donor = new Donor(donorId, userId, "O-", 30, "female",
                LocalDate.now(), false, true, true);
        DonorConnection connection = new DonorConnection(UUID.randomUUID(), requestId, donorId, "completed");
        connection.setCompletedAt(Instant.now());
        connection.setThankYouNote("Thank you for helping.");
        BloodRequest request = new BloodRequest(requestId, UUID.randomUUID(), "Private patient", "O+",
                "City Hospital", "Private address", "Springfield", null, 2, "Private requester",
                "5550100", "urgent", LocalDate.now(), "fulfilled", null, true, false);
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        when(connectionRepository.countByDonorIdAndStatusIgnoreCase(donorId, "completed")).thenReturn(1L);
        when(connectionRepository.findByDonorIdAndStatusIgnoreCase(
                donorId, "completed", PageRequest.of(0, 10,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC, "completedAt")
                                .and(org.springframework.data.domain.Sort.by(
                                        org.springframework.data.domain.Sort.Direction.DESC, "id")))))
                .thenReturn(new PageImpl<>(List.of(connection)));
        when(requestRepository.findAllById(Set.of(requestId))).thenReturn(List.of(request));

        var result = service.mine(new AuthUser(userId, null, "seeker"), 0, 10);

        assertThat(result.totalDonations()).isEqualTo(1);
        assertThat(result.nextEligibleDate()).isEqualTo(LocalDate.now().plusDays(90));
        assertThat(result.canDonateNow()).isFalse();
        assertThat(result.milestones()).extracting("achieved")
                .containsExactly(true, false, false, false);
        assertThat(result.items()).singleElement().satisfies(item -> {
            assertThat(item.bloodGroup()).isEqualTo("O+");
            assertThat(item.hospitalName()).isEqualTo("City Hospital");
            assertThat(item.city()).isEqualTo("Springfield");
            assertThat(item.units()).isEqualTo(1);
            assertThat(item.thankYouNote()).isEqualTo("Thank you for helping.");
        });
        assertThat(DonationHistoryResponseFields.itemFieldNames())
                .doesNotContain("patientName", "requesterId", "contactPerson", "contactNumber");
    }

    private static final class DonationHistoryResponseFields {
        static List<String> itemFieldNames() {
            return java.util.Arrays.stream(com.bloodbridge.dto.DonationHistoryResponse.Item.class
                            .getRecordComponents())
                    .map(java.lang.reflect.RecordComponent::getName).toList();
        }
    }
}
