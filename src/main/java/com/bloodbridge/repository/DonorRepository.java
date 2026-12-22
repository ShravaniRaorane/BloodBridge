package com.bloodbridge.repository;

import com.bloodbridge.entity.Donor;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DonorRepository extends JpaRepository<Donor, UUID> {
    Optional<Donor> findByUserId(UUID userId);
    boolean existsByUserId(UUID userId);

    @Query("""
            select donor from Donor donor
            join Profile profile on profile.id = donor.userId
            where (:bloodGroup = '' or lower(donor.bloodGroup) = :bloodGroup)
              and (:city = '' or lower(profile.city) = :city)
              and (:search = ''
                   or lower(coalesce(profile.fullName, '')) like concat('%', :search, '%')
                   or lower(coalesce(profile.city, '')) like concat('%', :search, '%')
                   or lower(coalesce(profile.locality, '')) like concat('%', :search, '%')
                   or lower(donor.bloodGroup) like concat('%', :search, '%'))
              and (:filterActive = false or donor.active = :active)
              and (:filterAvailability = false or donor.availability = :availability)
            order by donor.createdAt desc, donor.id asc
            """)
    Page<Donor> findAdminPage(
            @Param("bloodGroup") String bloodGroup,
            @Param("city") String city,
            @Param("search") String search,
            @Param("filterActive") boolean filterActive,
            @Param("active") boolean active,
            @Param("filterAvailability") boolean filterAvailability,
            @Param("availability") boolean availability,
            Pageable pageable);

    List<Donor> findByActiveTrueAndAvailabilityTrueAndContactConsentTrue();
    List<Donor> findByActiveTrueAndAvailabilityTrue();
    List<Donor> findByActiveTrueAndAvailabilityFalseAndLastDonationDateNotNull();
    long countByActiveTrue();
    long countByActiveTrueAndAvailabilityTrue();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select donor from Donor donor where donor.id = :id")
    Optional<Donor> findByIdForUpdate(@Param("id") UUID id);
}
