package com.bloodbridge.repository;

import com.bloodbridge.entity.DonorConnection;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DonorConnectionRepository extends JpaRepository<DonorConnection, UUID> {
    boolean existsByRequestIdAndDonorId(UUID requestId, UUID donorId);
    List<DonorConnection> findByRequestIdOrderByCreatedAtDesc(UUID requestId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select connection from DonorConnection connection where connection.requestId = :requestId "
            + "order by connection.createdAt, connection.id")
    List<DonorConnection> findByRequestIdForUpdate(@Param("requestId") UUID requestId);
    List<DonorConnection> findByDonorIdOrderByCreatedAtDesc(UUID donorId);
    List<DonorConnection> findByDonorIdAndRequestIdIn(UUID donorId, List<UUID> requestIds);
    Optional<DonorConnection> findByIdAndDonorId(UUID id, UUID donorId);
    Page<DonorConnection> findByDonorIdAndStatusIgnoreCase(UUID donorId, String status, Pageable pageable);
    long countByDonorIdAndStatusIgnoreCase(UUID donorId, String status);
    long countByRequestIdAndStatusIgnoreCase(UUID requestId, String status);
    @Query("""
            select count(connection) from DonorConnection connection
            where connection.requestId = :requestId
              and lower(connection.status) in :statuses
            """)
    long countByRequestIdAndStatuses(@Param("requestId") UUID requestId,
                                     @Param("statuses") List<String> statuses);

    @Modifying(flushAutomatically = true)
    @Query("delete from DonorConnection connection where connection.requestId = :requestId")
    int deleteAllByRequestId(@Param("requestId") UUID requestId);
    long countByStatusIgnoreCase(String status);
    boolean existsByDonorIdAndRequestIdAndStatusIn(UUID donorId, UUID requestId, List<String> statuses);

    @Query("""
            select count(connection) from DonorConnection connection
            join BloodRequest request on request.id = connection.requestId
            where connection.donorId = :donorId
              and request.requesterId = :requesterId
              and lower(connection.status) in ('accepted', 'completed')
            """)
    long countAcceptedConnectionsForRequester(@Param("donorId") UUID donorId,
                                               @Param("requesterId") UUID requesterId);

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
