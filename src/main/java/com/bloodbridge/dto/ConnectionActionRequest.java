package com.bloodbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ConnectionActionRequest(
        @NotBlank @Pattern(regexp = "^(accepted|declined)$", flags = Pattern.Flag.CASE_INSENSITIVE)
        String action) {
}
