package com.bloodbridge.dsa;

import com.bloodbridge.util.DistanceCalculator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DistanceCalculatorTest {

    @Test
    void calculatesDistanceBetweenMumbaiAndPuneWithinTolerance() {
        double distanceKm = DistanceCalculator.calculateKm(19.0760, 72.8777, 18.5204, 73.8567);

        assertThat(distanceKm).isBetween(119.0, 121.0);
    }

    @Test
    void samePointHasZeroDistance() {
        assertThat(DistanceCalculator.calculateKm(40.7128, -74.0060, 40.7128, -74.0060))
                .isZero();
    }
}
