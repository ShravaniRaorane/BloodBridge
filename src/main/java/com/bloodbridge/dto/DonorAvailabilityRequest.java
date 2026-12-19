package com.bloodbridge.dto;

import jakarta.validation.constraints.NotNull;

public record DonorAvailabilityRequest(@NotNull Boolean availability) {
}
