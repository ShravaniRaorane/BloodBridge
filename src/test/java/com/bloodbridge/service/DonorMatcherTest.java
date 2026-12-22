package com.bloodbridge.service;

import com.bloodbridge.dto.MatchResult;
import com.bloodbridge.dsa.BloodCompatibilityService;
import com.bloodbridge.dsa.DonorMatcher;
import com.bloodbridge.entity.Donor;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DonorMatcherTest {

    private final DonorMatcher matcher = new DonorMatcher(new BloodCompatibilityService());

    @Test
    void ranksMatchesDeduplicatesAndExcludesIneligibleDonorsWithoutPrivateData() {
        Donor localityOldest = donor("same-locality-oldest", "A+", "Center", "North",
                LocalDate.of(2020, 1, 1), true, true, true, "+1 (555) 000-0001");
        Donor localityNewer = donor("same-locality-newer", "A+", "Center", "North",
                LocalDate.of(2024, 1, 1), true, true, true, "5550000002");
        Donor duplicatePhone = donor("duplicate-phone", "O+", "Center", "North",
                LocalDate.of(2025, 1, 1), true, true, true, "1-555-000-0001");
        Donor sameCity = donor("same-city", "O-", "Center", "South",
                LocalDate.of(2021, 1, 1), true, true, true, "5550000003");
        Donor otherCity = donor("other-city", "A-", "West", "West",
                LocalDate.of(2021, 1, 1), true, true, true, "5550000004");
        Donor unavailable = donor("unavailable", "O-", "Center", "North",
                null, true, false, true, "5550000005");
        Donor inactive = donor("inactive", "O-", "Center", "North",
                null, false, true, true, "5550000006");
        Donor noConsent = donor("no-consent", "O-", "Center", "North",
                null, true, true, false, "5550000007");
        Donor duplicateId = new Donor(localityNewer.getId(), UUID.randomUUID(), "O-",
                25, "female", LocalDate.of(2025, 1, 1), true, true, true);
        duplicateId.setMatchData("other-profile", "Center", "North", "5550000099");

        ArrayList<Donor> donors = new ArrayList<>(List.of(localityNewer, localityOldest,
                duplicatePhone, sameCity, otherCity, unavailable, inactive, noConsent, duplicateId));
        List<MatchResult> matches = matcher.match(donors, "AB+", "Center", "North");

        assertThat(matches).extracting(MatchResult::displayName)
                .containsExactly("same-locality-oldest", "same-locality-newer", "same-city", "other-city");
        assertThat(matches.getFirst().matchReason()).contains("Same locality");
        assertThat(matches.get(2).matchReason()).contains("Same city");
        assertThat(matches.toString()).doesNotContain("555", "email");
        assertThat(MatchResult.class.getRecordComponents())
                .extracting(component -> component.getName())
                .doesNotContain("phone", "email", "profileId", "latitude", "longitude");
    }

    @Test
    void ranksExactBloodGroupBeforeCloserCompatibleDonors() {
        Donor compatible = donor("compatible", "O-", "Other", "Other",
                null, true, true, true, "5550000401");
        compatible.setLatitude(40.0);
        compatible.setLongitude(-74.0);
        Donor exact = donor("exact", "A+", "Other", "Other",
                null, true, true, true, "5550000402");
        exact.setLatitude(40.2);
        exact.setLongitude(-74.0);

        List<MatchResult> matches = matcher.match(new ArrayList<>(List.of(compatible, exact)),
                "A+", "Requested", null, 40.0, -74.0, 100);

        assertThat(matches).extracting(MatchResult::displayName).containsExactly("exact", "compatible");
    }

    @Test
    void keepsDonorsWithinRadiusAndDropsDonorsOutsideIt() {
        Donor inside = donor("inside-radius", "A+", "Other", "Other",
                null, true, true, true, "5550000101");
        inside.setLatitude(40.1);
        inside.setLongitude(-74.0);
        Donor outside = donor("outside-radius", "A+", "Other", "Other",
                null, true, true, true, "5550000102");
        outside.setLatitude(41.0);
        outside.setLongitude(-74.0);

        List<MatchResult> matches = matcher.match(new ArrayList<>(List.of(inside, outside)),
                "A+", "Requested", null, 40.0, -74.0, 20);

        assertThat(matches).extracting(MatchResult::displayName).containsExactly("inside-radius");
        assertThat(matches.getFirst().distanceKm()).isEqualTo(11.1);
    }

    @Test
    void keepsMissingCoordinatesAfterDonorsWithKnownDistance() {
        Donor knownDistance = donor("known-distance", "A+", "Other", "Other",
                null, true, true, true, "5550000201");
        knownDistance.setLatitude(40.05);
        knownDistance.setLongitude(-74.0);
        Donor unknownDistance = donor("unknown-distance", "A+", "Other", "Other",
                null, true, true, true, "5550000202");

        List<MatchResult> matches = matcher.match(new ArrayList<>(List.of(unknownDistance, knownDistance)),
                "A+", "Requested", null, 40.0, -74.0, 10);

        assertThat(matches).extracting(MatchResult::displayName)
                .containsExactly("known-distance", "unknown-distance");
        assertThat(matches.getLast().distanceKm()).isNull();
    }

    @Test
    void ordersKnownDistancesAscending() {
        Donor farther = donor("farther", "A+", "Other", "Other",
                null, true, true, true, "5550000301");
        farther.setLatitude(40.05);
        farther.setLongitude(-74.0);
        Donor nearer = donor("nearer", "A+", "Other", "Other",
                null, true, true, true, "5550000302");
        nearer.setLatitude(40.01);
        nearer.setLongitude(-74.0);

        List<MatchResult> matches = matcher.match(new ArrayList<>(List.of(farther, nearer)),
                "A+", "Requested", null, 40.0, -74.0, 10);

        assertThat(matches).extracting(MatchResult::displayName)
                .containsExactly("nearer", "farther");
        assertThat(matches).extracting(MatchResult::distanceKm)
                .containsExactly(1.1, 5.6);
    }

    private static Donor donor(String name, String bloodGroup, String city, String locality,
                               LocalDate lastDonation, boolean active, boolean available,
                               boolean consent, String phone) {
        Donor donor = new Donor(UUID.nameUUIDFromBytes(name.getBytes()), UUID.randomUUID(),
                bloodGroup, 25, "female", lastDonation, available, active, consent);
        donor.setMatchData(name, city, locality, phone);
        return donor;
    }
}
