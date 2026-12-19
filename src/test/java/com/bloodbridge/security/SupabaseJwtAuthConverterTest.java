package com.bloodbridge.security;

import com.bloodbridge.entity.Profile;
import com.bloodbridge.repository.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SupabaseJwtAuthConverterTest {

    private final ProfileRepository profileRepository = mock(ProfileRepository.class);
    private SupabaseJwtAuthConverter converter;

    @BeforeEach
    void setUp() {
        converter = new SupabaseJwtAuthConverter(profileRepository, new AdminAllowlist("admin@example.com"));
    }

    @Test
    void usesDatabaseRoleInsteadOfTokenRole() {
        UUID id = UUID.randomUUID();
        when(profileRepository.findById(id))
                .thenReturn(Optional.of(new Profile(id, "Alex Donor", "alex@example.com", "seeker")));

        Authentication authentication = converter.convert(jwt(id, "admin"));

        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_SEEKER");
        assertThat(authentication.getPrincipal()).isInstanceOf(AuthUser.class);
        assertThat(((AuthUser) authentication.getPrincipal()).isAdmin()).isFalse();
    }

    @Test
    void grantsAdminAuthorityWhenDatabaseRoleAndAllowlistBothMatch() {
        UUID id = UUID.randomUUID();
        when(profileRepository.findById(id))
                .thenReturn(Optional.of(new Profile(id, "Admin", "admin@example.com", "admin")));

        Authentication authentication = converter.convert(jwt(id, "seeker"));

        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_ADMIN");
        assertThat(((AuthUser) authentication.getPrincipal()).isAdmin()).isTrue();
    }

    @Test
    void adminDatabaseRoleWithoutAllowlistedEmailIsDowngradedToSeeker() {
        UUID id = UUID.randomUUID();
        when(profileRepository.findById(id))
                .thenReturn(Optional.of(new Profile(id, "Admin", "other@example.com", "admin")));

        Authentication authentication = converter.convert(jwt(id, "admin"));

        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_SEEKER");
        assertThat(((AuthUser) authentication.getPrincipal()).isAdmin()).isFalse();
    }

    @Test
    void allowlistedEmailWithSeekerDatabaseRoleRemainsSeeker() {
        UUID id = UUID.randomUUID();
        when(profileRepository.findById(id))
                .thenReturn(Optional.of(new Profile(id, "Seeker", "admin@example.com", "seeker")));

        Authentication authentication = converter.convert(jwt(id, "admin"));

        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_SEEKER");
        assertThat(((AuthUser) authentication.getPrincipal()).isAdmin()).isFalse();
    }

    @Test
    void emptyAllowlistDoesNotGrantAdminAuthority() {
        UUID id = UUID.randomUUID();
        SupabaseJwtAuthConverter emptyAllowlistConverter =
                new SupabaseJwtAuthConverter(profileRepository, new AdminAllowlist(""));
        when(profileRepository.findById(id))
                .thenReturn(Optional.of(new Profile(id, "Admin", "admin@example.com", "admin")));

        Authentication authentication = emptyAllowlistConverter.convert(jwt(id, "admin"));

        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_SEEKER");
    }

    @Test
    void allowlistEmailComparisonIsTrimmedAndCaseInsensitive() {
        UUID id = UUID.randomUUID();
        SupabaseJwtAuthConverter caseInsensitiveConverter =
                new SupabaseJwtAuthConverter(profileRepository, new AdminAllowlist(" ADMIN@EXAMPLE.COM , other@example.com "));
        when(profileRepository.findById(id))
                .thenReturn(Optional.of(new Profile(id, "Admin", " admin@example.com ", "admin")));

        Authentication authentication = caseInsensitiveConverter.convert(jwt(id, "seeker"));

        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
    }

    @Test
    void rejectsUnknownUser() {
        UUID id = UUID.randomUUID();
        when(profileRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> converter.convert(jwt(id, "admin")))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .satisfies(exception -> assertThat(
                        ((OAuth2AuthenticationException) exception).getError().getErrorCode())
                        .isEqualTo("invalid_token"));
    }

    private Jwt jwt(UUID id, String tokenRole) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(id.toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("role", tokenRole)
                .build();
    }
}
