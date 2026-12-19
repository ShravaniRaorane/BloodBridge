package com.bloodbridge.dto;

import jakarta.validation.constraints.NotBlank;

public record RequestStatusRequest(@NotBlank String status) {
}
