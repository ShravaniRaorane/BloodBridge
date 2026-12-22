package com.bloodbridge.util;

public final class DistanceCalculator {

    private static final double EARTH_RADIUS_KM = 6371.0088;

    private DistanceCalculator() {
    }

    public static double calculateKm(double latitude1, double longitude1,
                                     double latitude2, double longitude2) {
        double latitude1Radians = Math.toRadians(latitude1);
        double latitude2Radians = Math.toRadians(latitude2);
        double latitudeDifference = Math.toRadians(latitude2 - latitude1);
        double longitudeDifference = Math.toRadians(longitude2 - longitude1);

        double haversine = Math.pow(Math.sin(latitudeDifference / 2), 2)
                + Math.cos(latitude1Radians) * Math.cos(latitude2Radians)
                * Math.pow(Math.sin(longitudeDifference / 2), 2);
        double boundedHaversine = Math.min(1.0, Math.max(0.0, haversine));
        double angularDistance = 2 * Math.atan2(
                Math.sqrt(boundedHaversine), Math.sqrt(1.0 - boundedHaversine));
        return EARTH_RADIUS_KM * angularDistance;
    }
}
