package com.bloodbridge.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class AdminAllowlist {

    private final Set<String> emails;

    public AdminAllowlist(@Value("${app.admin.emails:}") String configuredEmails) {
        emails = Arrays.stream(configuredEmails.split(","))
                .map(String::trim)
                .filter(email -> !email.isEmpty())
                .map(email -> email.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isAllowed(String email) {
        return email != null && emails.contains(email.trim().toLowerCase(Locale.ROOT));
    }

    public String effectiveRole(String profileRole, String email) {
        if ("admin".equalsIgnoreCase(profileRole)) {
            return isAllowed(email) ? "admin" : "seeker";
        }
        return "seeker";
    }
}
