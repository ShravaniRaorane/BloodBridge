package com.bloodbridge.dto;

import jakarta.validation.constraints.NotNull;

public record AdminDonorStatusRequest(@NotNull Boolean active) {
}
