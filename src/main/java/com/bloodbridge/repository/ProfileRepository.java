package com.bloodbridge.repository;

import com.bloodbridge.entity.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {
    long countByRole(String role);
    List<Profile> findByRole(String role);
}
