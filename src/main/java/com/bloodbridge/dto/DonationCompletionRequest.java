package com.bloodbridge.dto;

import jakarta.validation.constraints.Size;

public record DonationCompletionRequest(@Size(max = 300) String thankYouNote) {
}
