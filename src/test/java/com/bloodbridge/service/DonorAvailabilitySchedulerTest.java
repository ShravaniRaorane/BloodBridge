package com.bloodbridge.service;

import com.bloodbridge.entity.Donor;
import com.bloodbridge.repository.DonorRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DonorAvailabilitySchedulerTest {

    private final DonorRepository donorRepository = mock(DonorRepository.class);
    private final DonorAvailabilityScheduler scheduler = new DonorAvailabilityScheduler(
            donorRepository, new DonationCooldownService(90));

    @Test
    void restoresOnlyActiveDonorsWhoseCooldownHasEnded() {
        Donor eligible = donor(LocalDate.now().minusDays(90));
        Donor stillCoolingDown = donor(LocalDate.now().minusDays(89));
        when(donorRepository.findByActiveTrueAndAvailabilityFalseAndLastDonationDateNotNull())
                .thenReturn(List.of(eligible, stillCoolingDown));

        scheduler.restoreAvailabilityAfterCooldown();

        assertThat(eligible.isAvailable()).isTrue();
        assertThat(stillCoolingDown.isAvailable()).isFalse();
        verify(donorRepository).saveAll(List.of(eligible));
    }

    private static Donor donor(LocalDate lastDonationDate) {
        return new Donor(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
                "O+", 25, "female", lastDonationDate, false, true, true);
    }
}
