package com.bloodbridge.service;

import com.bloodbridge.entity.Donor;
import com.bloodbridge.repository.DonorRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Component
public class DonorAvailabilityScheduler {

    private final DonorRepository donorRepository;
    private final DonationCooldownService cooldownService;

    public DonorAvailabilityScheduler(DonorRepository donorRepository,
                                     DonationCooldownService cooldownService) {
        this.donorRepository = donorRepository;
        this.cooldownService = cooldownService;
    }

    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void restoreAvailabilityAfterCooldown() {
        List<Donor> donors = donorRepository.findByActiveTrueAndAvailabilityFalseAndLastDonationDateNotNull();
        LocalDate today = cooldownService.today();
        // The schema does not record why availability was disabled, so an active donor manually paused
        // with an expired donation date can also be reactivated; inactive donors are excluded.
        List<Donor> eligibleDonors = donors.stream()
                .filter(donor -> !cooldownService.nextEligibleDate(donor.getLastDonationDate()).isAfter(today))
                .toList();
        eligibleDonors.forEach(donor -> donor.setAvailable(true));
        donorRepository.saveAll(eligibleDonors);
    }
}
