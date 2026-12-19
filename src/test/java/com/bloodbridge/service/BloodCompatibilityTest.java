package com.bloodbridge.service;

import com.bloodbridge.dsa.BloodCompatibilityService;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BloodCompatibilityTest {

    private final BloodCompatibilityService compatibility = new BloodCompatibilityService();

    @Test
    void redCellMatrixCoversAllSixtyFourPairs() {
        Map<String, Set<String>> expected = Map.of(
                "O-", Set.of("O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"),
                "O+", Set.of("O+", "A+", "B+", "AB+"),
                "A-", Set.of("A-", "A+", "AB-", "AB+"),
                "A+", Set.of("A+", "AB+"),
                "B-", Set.of("B-", "B+", "AB-", "AB+"),
                "B+", Set.of("B+", "AB+"),
                "AB-", Set.of("AB-", "AB+"),
                "AB+", Set.of("AB+"));

        for (String donor : expected.keySet()) {
            for (String recipient : expected.keySet()) {
                assertThat(compatibility.canDonate(donor, recipient))
                        .as("%s donor to %s recipient", donor, recipient)
                        .isEqualTo(expected.get(donor).contains(recipient));
            }
        }
        assertThat(compatibility.canDonate("unknown", "O-")).isFalse();
        assertThat(compatibility.canDonate(null, "O-")).isFalse();
        for (String recipient : expected.keySet()) {
            Set<String> compatibleDonors = expected.entrySet().stream()
                    .filter(entry -> entry.getValue().contains(recipient))
                    .map(Map.Entry::getKey)
                    .collect(java.util.stream.Collectors.toSet());
            assertThat(compatibility.compatibleDonorGroups(recipient)).isEqualTo(compatibleDonors);
        }
    }
}
