package com.bloodbridge.dto;

import jakarta.validation.constraints.NotBlank;

public record AdminRequestStatusRequest(@NotBlank String status) {
}
