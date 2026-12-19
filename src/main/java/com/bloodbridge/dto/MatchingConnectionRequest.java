package com.bloodbridge.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record MatchingConnectionRequest(@NotNull UUID requestId, @NotNull UUID donorId) {
}
