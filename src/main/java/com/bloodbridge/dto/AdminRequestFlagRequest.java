package com.bloodbridge.dto;

import jakarta.validation.constraints.NotNull;

public record AdminRequestFlagRequest(@NotNull Boolean flagged) {
}
