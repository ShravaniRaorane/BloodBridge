package com.bloodbridge.repository;

import com.bloodbridge.entity.DonorConnection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DonorConnectionRepository extends JpaRepository<DonorConnection, UUID> {
    boolean existsByRequestIdAndDonorId(UUID requestId, UUID donorId);
    List<DonorConnection> findByRequestIdOrderByCreatedAtDesc(UUID requestId);
    List<DonorConnection> findByDonorIdOrderByCreatedAtDesc(UUID donorId);
    List<DonorConnection> findByDonorIdAndRequestIdIn(UUID donorId, List<UUID> requestIds);
    Optional<DonorConnection> findByIdAndDonorId(UUID id, UUID donorId);

    @Query("""
            select connection from DonorConnection connection
            join BloodRequest request on request.id = connection.requestId
            where request.requesterId = :requesterId
            order by connection.createdAt desc
            """)
    List<DonorConnection> findByRequesterId(@Param("requesterId") UUID requesterId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select connection from DonorConnection connection where connection.id = :id")
    Optional<DonorConnection> findByIdForUpdate(@Param("id") UUID id);
}
