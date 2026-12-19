package com.bloodbridge.security;

import com.bloodbridge.entity.Profile;
import com.bloodbridge.repository.ProfileRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.Jwt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.Locale;

@Component
public class SupabaseJwtAuthConverter implements Converter<Jwt, Authentication> {

    private static final Logger log = LoggerFactory.getLogger(SupabaseJwtAuthConverter.class);
    private final ProfileRepository profileRepository;
    private final AdminAllowlist adminAllowlist;

    public SupabaseJwtAuthConverter(ProfileRepository profileRepository, AdminAllowlist adminAllowlist) {
        this.profileRepository = profileRepository;
        this.adminAllowlist = adminAllowlist;
    }

    @Override
    public Authentication convert(Jwt jwt) {
        UUID userId;
        try {
            String subject = jwt.getSubject();
            userId = UUID.fromString(subject);
            if (!userId.toString().equalsIgnoreCase(subject)) {
                throw invalidToken();
            }
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw invalidToken();
        }

        Profile profile = profileRepository.findById(userId)
                .orElseThrow(SupabaseJwtAuthConverter::invalidToken);
        String effectiveRole = adminAllowlist.effectiveRole(profile.getRole(), profile.getEmail());
        if ("admin".equalsIgnoreCase(profile.getRole()) && !adminAllowlist.isAllowed(profile.getEmail())) {
            log.warn("Admin role denied because profile email is not allowlisted (profileId={})", profile.getId());
        }
        AuthUser authUser = new AuthUser(profile.getId(), profile.getEmail(), effectiveRole);
        SimpleGrantedAuthority authority = new SimpleGrantedAuthority(
                "ROLE_" + effectiveRole.toUpperCase(Locale.ROOT));

        return new UsernamePasswordAuthenticationToken(authUser, jwt, java.util.List.of(authority));
    }

    private static OAuth2AuthenticationException invalidToken() {
        return new OAuth2AuthenticationException(new OAuth2Error("invalid_token"));
    }
}
