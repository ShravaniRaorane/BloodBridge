package com.bloodbridge.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class DonationCooldownServiceTest {

    @Test
    void usesConfiguredBusinessZoneAndAllowsDonationOnTheEligibilityDate() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T19:00:00Z"), ZoneId.of("Asia/Kolkata"));
        DonationCooldownService service = new DonationCooldownService(90, clock);

        assertThat(service.today()).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(service.nextEligibleDate(LocalDate.of(2026, 9, 23)))
                .isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(service.canDonateNow(LocalDate.of(2026, 9, 23))).isTrue();
        assertThat(service.canDonateNow(LocalDate.of(2026, 9, 24))).isFalse();
    }
}
