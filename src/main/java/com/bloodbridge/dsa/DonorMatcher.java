package com.bloodbridge.dsa;

import com.bloodbridge.dto.MatchResult;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.util.DistanceCalculator;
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
        return match(donors, recipientBloodGroup, city, locality, null, null, 10);
    }

    public ArrayList<MatchResult> match(ArrayList<Donor> donors, String recipientBloodGroup,
                                        String city, String locality, Double requestLatitude,
                                        Double requestLongitude, int radiusKm) {
        HashMap<String, List<Donor>> donorsByBloodGroup = new HashMap<>();
        for (Donor donor : donors) {
            if (donor == null || donor.getBloodGroup() == null) {
                continue;
            }
            donorsByBloodGroup.computeIfAbsent(donor.getBloodGroup().toUpperCase(Locale.ROOT),
                    ignored -> new ArrayList<>()).add(donor);
        }

        Set<String> compatibleGroups = compatibilityService.compatibleDonorGroups(recipientBloodGroup);
        ArrayList<RankedDonor> eligible = new ArrayList<>();
        for (Map.Entry<String, List<Donor>> group : donorsByBloodGroup.entrySet()) {
            if (compatibleGroups.contains(group.getKey())) {
                for (Donor donor : group.getValue()) {
                    if (donor.isActive() && donor.isAvailable() && donor.hasContactConsent()) {
                        Double distanceKm = distanceKm(donor, requestLatitude, requestLongitude);
                        if (distanceKm == null || distanceKm <= radiusKm) {
                            eligible.add(new RankedDonor(donor, distanceKm));
                        }
                    }
                }
            }
        }

        eligible.sort(Comparator
                .comparingInt((RankedDonor candidate) ->
                        exactMatchRank(candidate.donor(), recipientBloodGroup))
                .thenComparingInt(candidate -> candidate.distanceKm() == null ? 1 : 0)
                .thenComparing(RankedDonor::distanceKm,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(candidate ->
                        locationRank(candidate.donor(), city, locality))
                .thenComparing(candidate -> candidate.donor().isAvailable(), Comparator.reverseOrder())
                .thenComparing(candidate -> candidate.donor().getLastDonationDate(),
                        Comparator.nullsFirst(Comparator.naturalOrder())));

        Set<UUID> donorIds = new HashSet<>();
        Set<String> normalizedPhones = new HashSet<>();
        ArrayList<MatchResult> results = new ArrayList<>(eligible.size());
        for (RankedDonor candidate : eligible) {
            Donor donor = candidate.donor();
            if (!donorIds.add(donor.getId())) {
                continue;
            }
            String normalizedPhone = normalizePhone(donor.getMatchPhone());
            if (normalizedPhone != null && !normalizedPhones.add(normalizedPhone)) {
                continue;
            }
            results.add(new MatchResult(donor.getId(), donor.getMatchDisplayName(), donor.getBloodGroup(),
                    donor.getMatchCity(), donor.getMatchLocality(), donor.getLastDonationDate(),
                    matchReason(donor, city, locality), roundDistance(candidate.distanceKm())));
        }
        return results;
    }

    private static int exactMatchRank(Donor donor, String recipientBloodGroup) {
        return donor.getBloodGroup().equalsIgnoreCase(recipientBloodGroup) ? 0 : 1;
    }

    private static Double distanceKm(Donor donor, Double requestLatitude, Double requestLongitude) {
        if (requestLatitude == null || requestLongitude == null
                || donor.getLatitude() == null || donor.getLongitude() == null) {
            return null;
        }
        return DistanceCalculator.calculateKm(requestLatitude, requestLongitude,
                donor.getLatitude(), donor.getLongitude());
    }

    private static Double roundDistance(Double distanceKm) {
        return distanceKm == null ? null : Math.round(distanceKm * 10.0) / 10.0;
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

    private record RankedDonor(Donor donor, Double distanceKm) {
    }
}
