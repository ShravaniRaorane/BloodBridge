package com.bloodbridge.dsa;

import com.bloodbridge.dto.MatchResult;
import com.bloodbridge.entity.Donor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class DonorMatcher {

    private final BloodCompatibilityService compatibilityService;

    public DonorMatcher(BloodCompatibilityService compatibilityService) {
        this.compatibilityService = compatibilityService;
    }

    public ArrayList<MatchResult> match(ArrayList<Donor> donors, String recipientBloodGroup,
                                        String city, String locality) {
        HashMap<String, List<Donor>> donorsByBloodGroup = new HashMap<>();
        for (Donor donor : donors) {
            if (donor == null || donor.getBloodGroup() == null) {
                continue;
            }
            donorsByBloodGroup.computeIfAbsent(donor.getBloodGroup().toUpperCase(Locale.ROOT),
                    ignored -> new ArrayList<>()).add(donor);
        }

        Set<String> compatibleGroups = compatibilityService.compatibleDonorGroups(recipientBloodGroup);
        ArrayList<Donor> eligible = new ArrayList<>();
        for (Map.Entry<String, List<Donor>> group : donorsByBloodGroup.entrySet()) {
            if (compatibleGroups.contains(group.getKey())) {
                for (Donor donor : group.getValue()) {
                    if (donor.isActive() && donor.isAvailable() && donor.hasContactConsent()) {
                        eligible.add(donor);
                    }
                }
            }
        }

        eligible.sort(Comparator
                .comparingInt((Donor donor) -> locationRank(donor, city, locality))
                .thenComparing(Donor::isAvailable, Comparator.reverseOrder())
                .thenComparing(Donor::getLastDonationDate,
                        Comparator.nullsFirst(Comparator.naturalOrder())));

        Set<UUID> donorIds = new HashSet<>();
        Set<String> normalizedPhones = new HashSet<>();
        ArrayList<MatchResult> results = new ArrayList<>(eligible.size());
        for (Donor donor : eligible) {
            if (!donorIds.add(donor.getId())) {
                continue;
            }
            String normalizedPhone = normalizePhone(donor.getMatchPhone());
            if (normalizedPhone != null && !normalizedPhones.add(normalizedPhone)) {
                continue;
            }
            results.add(new MatchResult(donor.getId(), donor.getMatchDisplayName(), donor.getBloodGroup(),
                    donor.getMatchCity(), donor.getMatchLocality(), donor.getLastDonationDate(),
                    matchReason(donor, city, locality)));
        }
        return results;
    }

    private static int locationRank(Donor donor, String city, String locality) {
        if (sameLocation(donor.getMatchLocality(), locality)
                && (city == null || city.isBlank() || sameLocation(donor.getMatchCity(), city))) {
            return 0;
        }
        return sameLocation(donor.getMatchCity(), city) ? 1 : 2;
    }

    private static String matchReason(Donor donor, String city, String locality) {
        if (sameLocation(donor.getMatchLocality(), locality)
                && (city == null || city.isBlank() || sameLocation(donor.getMatchCity(), city))) {
            return "Same locality, compatible " + donor.getBloodGroup();
        }
        if (sameLocation(donor.getMatchCity(), city)) {
            return "Same city, compatible " + donor.getBloodGroup();
        }
        return "Compatible " + donor.getBloodGroup();
    }

    private static boolean sameLocation(String first, String second) {
        return first != null && second != null && !first.isBlank() && !second.isBlank()
                && first.trim().equalsIgnoreCase(second.trim());
    }

    private static String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String normalized = phone.replaceAll("[^0-9]", "");
        return normalized.isEmpty() ? null : normalized;
    }
}
