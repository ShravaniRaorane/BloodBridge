package com.bloodbridge.dsa;

import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Service
public class BloodCompatibilityService {

    private static final Map<String, Set<String>> RED_CELL_COMPATIBILITY = Map.of(
            "O-", Set.of("O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"),
            "O+", Set.of("O+", "A+", "B+", "AB+"),
            "A-", Set.of("A-", "A+", "AB-", "AB+"),
            "A+", Set.of("A+", "AB+"),
            "B-", Set.of("B-", "B+", "AB-", "AB+"),
            "B+", Set.of("B+", "AB+"),
            "AB-", Set.of("AB-", "AB+"),
            "AB+", Set.of("AB+"));

    private static final Map<String, Set<String>> COMPATIBLE_DONORS = buildCompatibleDonors();

    public boolean canDonate(String donorBloodGroup, String recipientBloodGroup) {
        if (donorBloodGroup == null || recipientBloodGroup == null) {
            return false;
        }
        return RED_CELL_COMPATIBILITY.getOrDefault(donorBloodGroup.toUpperCase(Locale.ROOT), Set.of())
                .contains(recipientBloodGroup.toUpperCase(Locale.ROOT));
    }

    public Set<String> compatibleDonorGroups(String recipientBloodGroup) {
        if (recipientBloodGroup == null) {
            return Set.of();
        }
        return COMPATIBLE_DONORS.getOrDefault(recipientBloodGroup.toUpperCase(Locale.ROOT), Set.of());
    }

    private static Map<String, Set<String>> buildCompatibleDonors() {
        Map<String, Set<String>> result = new HashMap<>();
        for (String donor : RED_CELL_COMPATIBILITY.keySet()) {
            for (String recipient : RED_CELL_COMPATIBILITY.get(donor)) {
                result.computeIfAbsent(recipient, ignored -> new HashSet<>()).add(donor);
            }
        }
        Map<String, Set<String>> immutable = new HashMap<>();
        result.forEach((group, donors) -> immutable.put(group, Set.copyOf(donors)));
        return Map.copyOf(immutable);
    }
}
