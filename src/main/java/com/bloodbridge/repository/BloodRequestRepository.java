package com.bloodbridge.repository;

import com.bloodbridge.entity.BloodRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.time.LocalDate;
import java.util.UUID;

public interface BloodRequestRepository extends JpaRepository<BloodRequest, UUID> {
    List<BloodRequest> findByRequesterIdOrderByCreatedAtDesc(UUID requesterId);
    List<BloodRequest> findByStatusIn(List<String> statuses);
    List<BloodRequest> findByStatusInAndFlaggedFalse(List<String> statuses);

    @Query(value = """
            select request from BloodRequest request
            where lower(request.status) in ('pending', 'matching', 'matched')
              and request.requiredDate >= :today
              and request.flagged = false
              and request.requesterId <> :requesterId
              and upper(request.bloodGroup) in :compatibleGroups
              and (:bloodGroup = '' or upper(request.bloodGroup) = :bloodGroup)
              and (:city = '' or lower(coalesce(request.city, '')) like concat('%', :city, '%'))
              and (:locality = '' or lower(coalesce(request.locality, '')) like concat('%', :locality, '%'))
              and (:filterUrgency = false or lower(request.urgency) in :urgencies)
              and (:neededWithinDays < 0 or request.requiredDate <= :requiredBy)
              and (:hospital = '' or lower(coalesce(request.hospitalName, '')) like concat('%', :hospital, '%'))
              and (:minUnits = 0 or request.unitsRequired >= :minUnits)
              and (select count(connection.id) from DonorConnection connection
                   where connection.requestId = request.id
                     and lower(connection.status) in ('accepted', 'completed')) < request.unitsRequired
              and (:hideOffered = false or not exists (
                    select connection.id from DonorConnection connection
                    where connection.requestId = request.id and connection.donorId = :donorId
              ))
            order by
              case when :sort = 'urgency' then
                  case lower(request.urgency)
                      when 'critical' then 3
                      when 'urgent' then 2
                      when 'normal' then 1
                      else 0
                  end
                  else 0
              end desc,
              case when :sort = 'urgency' then request.createdAt else null end asc,
              case when :sort = 'date' then request.requiredDate else null end asc,
              case when :sort = 'date' then
                  case lower(request.urgency)
                      when 'critical' then 3
                      when 'urgent' then 2
                      when 'normal' then 1
                      else 0
                  end
                  else 0
              end desc,
              case when :sort = 'date' then request.createdAt else null end asc,
              case when :sort = 'newest' then request.createdAt else null end desc,
              request.id asc
            """,
            countQuery = """
            select count(request) from BloodRequest request
            where lower(request.status) in ('pending', 'matching', 'matched')
              and request.requiredDate >= :today
              and request.flagged = false
              and request.requesterId <> :requesterId
              and upper(request.bloodGroup) in :compatibleGroups
              and (:bloodGroup = '' or upper(request.bloodGroup) = :bloodGroup)
              and (:city = '' or lower(coalesce(request.city, '')) like concat('%', :city, '%'))
              and (:locality = '' or lower(coalesce(request.locality, '')) like concat('%', :locality, '%'))
              and (:filterUrgency = false or lower(request.urgency) in :urgencies)
              and (:neededWithinDays < 0 or request.requiredDate <= :requiredBy)
              and (:hospital = '' or lower(coalesce(request.hospitalName, '')) like concat('%', :hospital, '%'))
              and (:minUnits = 0 or request.unitsRequired >= :minUnits)
              and (select count(connection.id) from DonorConnection connection
                   where connection.requestId = request.id
                     and lower(connection.status) in ('accepted', 'completed')) < request.unitsRequired
              and (:hideOffered = false or not exists (
                    select connection.id from DonorConnection connection
                    where connection.requestId = request.id and connection.donorId = :donorId
              ))
            """)
    Page<BloodRequest> findDonationPage(
            @Param("requesterId") UUID requesterId,
            @Param("donorId") UUID donorId,
            @Param("today") LocalDate today,
            @Param("compatibleGroups") List<String> compatibleGroups,
            @Param("bloodGroup") String bloodGroup,
            @Param("city") String city,
            @Param("locality") String locality,
            @Param("filterUrgency") boolean filterUrgency,
            @Param("urgencies") List<String> urgencies,
            @Param("neededWithinDays") int neededWithinDays,
            @Param("requiredBy") LocalDate requiredBy,
            @Param("hospital") String hospital,
            @Param("minUnits") int minUnits,
            @Param("hideOffered") boolean hideOffered,
            @Param("sort") String sort,
            Pageable pageable);

    @Query("""
            select distinct request.city from BloodRequest request
            where lower(request.status) in ('pending', 'matching', 'matched')
              and request.requiredDate >= :today
              and request.flagged = false
              and request.requesterId <> :requesterId
              and upper(request.bloodGroup) in :compatibleGroups
              and request.city is not null
              and trim(request.city) <> ''
              and (select count(connection.id) from DonorConnection connection
                   where connection.requestId = request.id
                     and lower(connection.status) in ('accepted', 'completed')) < request.unitsRequired
            """)
    List<String> findDonationCities(
            @Param("requesterId") UUID requesterId,
            @Param("today") LocalDate today,
            @Param("compatibleGroups") List<String> compatibleGroups);

    @Query("""
            select request from BloodRequest request
            where (:bloodGroup = '' or lower(request.bloodGroup) = :bloodGroup)
              and (:city = '' or lower(request.city) = :city)
              and (:status = '' or lower(request.status) = :status)
              and (:urgency = '' or lower(request.urgency) = :urgency)
              and (:filterFlagged = false or request.flagged = :flagged)
            order by case lower(request.urgency)
                         when 'critical' then 0
                         when 'urgent' then 1
                         else 2
                     end,
                     case lower(request.status)
                         when 'pending' then 0
                         when 'matching' then 1
                         when 'matched' then 2
                         else 3
                     end,
                     request.requiredDate asc,
                     request.createdAt desc,
                     request.id asc
            """)
    Page<BloodRequest> findAdminPage(
            @Param("bloodGroup") String bloodGroup,
            @Param("city") String city,
            @Param("status") String status,
            @Param("urgency") String urgency,
            @Param("filterFlagged") boolean filterFlagged,
            @Param("flagged") boolean flagged,
            Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from BloodRequest request where request.status in :statuses and request.requiredDate < :date order by request.requiredDate, request.id")
    List<BloodRequest> findByStatusInAndRequiredDateBeforeForUpdate(
            @Param("statuses") List<String> statuses, @Param("date") LocalDate date);
    List<BloodRequest> findByStatusOrderByCreatedAtDesc(String status);
    long countByStatus(String status);
    long countByStatusIn(List<String> statuses);
    long countByStatusInAndFlaggedFalse(List<String> statuses);
    long countByUrgencyAndStatusIn(String urgency, List<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from BloodRequest request where request.id = :id")
    java.util.Optional<BloodRequest> findByIdForUpdate(@Param("id") UUID id);
}
