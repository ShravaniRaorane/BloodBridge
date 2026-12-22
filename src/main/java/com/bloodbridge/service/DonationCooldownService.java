package com.bloodbridge.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;

@Service
public class DonationCooldownService {

    private final int cooldownDays;
    private final Clock clock;

    @Autowired
    public DonationCooldownService(@Value("${app.donation.cooldown-days:90}") int cooldownDays, Clock clock) {
        if (cooldownDays < 0) {
            throw new IllegalArgumentException("Donation cooldown days cannot be negative");
        }
        this.cooldownDays = cooldownDays;
        this.clock = clock;
    }

    public DonationCooldownService(int cooldownDays) {
        this(cooldownDays, Clock.systemDefaultZone());
    }

    public LocalDate nextEligibleDate(LocalDate lastDonationDate) {
        return lastDonationDate == null ? null : lastDonationDate.plusDays(cooldownDays);
    }

    public boolean canDonateNow(LocalDate lastDonationDate) {
        LocalDate nextEligibleDate = nextEligibleDate(lastDonationDate);
        return nextEligibleDate == null || !nextEligibleDate.isAfter(today());
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public int cooldownDays() {
        return cooldownDays;
    }
}
