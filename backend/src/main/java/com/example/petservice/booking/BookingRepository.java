package com.example.petservice.booking;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {
  List<Booking> findByCustomerIdOrderByCreatedAtDescIdDesc(Long customerId);

  List<Booking> findByAssignedStaffIdOrderByCreatedAtDescIdDesc(Long staffId);

  List<Booking> findAllByOrderByCreatedAtDescIdDesc();

  @Query(
      value = """
          select b from Booking b
          where (:customerId is null or b.customer.id = :customerId)
            and (:staffId is null or b.assignedStaff.id = :staffId)
            and (:status is null or b.status = :status)
          order by b.createdAt desc, b.id desc
          """,
      countQuery = """
          select count(b) from Booking b
          where (:customerId is null or b.customer.id = :customerId)
            and (:staffId is null or b.assignedStaff.id = :staffId)
            and (:status is null or b.status = :status)
          """
  )
  Page<Booking> searchNewest(
      @Param("customerId") Long customerId,
      @Param("staffId") Long staffId,
      @Param("status") BookingStatus status,
      Pageable pageable
  );

  @Query(
      value = """
          select b from Booking b
          where (:customerId is null or b.customer.id = :customerId)
            and (:staffId is null or b.assignedStaff.id = :staffId)
            and (:status is null or b.status = :status)
          order by
            case b.status
              when com.example.petservice.booking.BookingStatus.PENDING then 0
              when com.example.petservice.booking.BookingStatus.ASSIGNED then 1
              when com.example.petservice.booking.BookingStatus.COMPLETED then 2
              else 3
            end,
            b.createdAt desc,
            b.id desc
          """,
      countQuery = """
          select count(b) from Booking b
          where (:customerId is null or b.customer.id = :customerId)
            and (:staffId is null or b.assignedStaff.id = :staffId)
            and (:status is null or b.status = :status)
          """
  )
  Page<Booking> searchByStatus(
      @Param("customerId") Long customerId,
      @Param("staffId") Long staffId,
      @Param("status") BookingStatus status,
      Pageable pageable
  );

  @Query("""
      select b.status, count(b) from Booking b
      where (:customerId is null or b.customer.id = :customerId)
        and (:staffId is null or b.assignedStaff.id = :staffId)
      group by b.status
      """)
  List<Object[]> countByStatus(@Param("customerId") Long customerId, @Param("staffId") Long staffId);

  boolean existsByPetId(Long petId);

  boolean existsByCustomerId(Long customerId);

  boolean existsByAssignedStaffId(Long staffId);

  boolean existsByAssignedStaffIdAndStatusIn(Long staffId, Collection<BookingStatus> statuses);

  boolean existsByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
      Long petId,
      OffsetDateTime scheduledAt,
      BookingStatus status
  );

  long countByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
      Long petId,
      OffsetDateTime scheduledAt,
      BookingStatus status
  );

  long countByServiceIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
      Long serviceId,
      OffsetDateTime scheduledAt,
      BookingStatus status
  );

  boolean existsByServiceIdAndScheduledAtAndStatusNot(Long serviceId, OffsetDateTime scheduledAt, BookingStatus status);

  boolean existsByServiceIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
      Long serviceId,
      OffsetDateTime scheduledAt,
      BookingStatus status
  );

  boolean existsByAssignedStaffIdAndScheduledAtAndStatusNotAndIdNot(
      Long staffId,
      OffsetDateTime scheduledAt,
      BookingStatus status,
      Long id
  );

  @org.springframework.data.jpa.repository.Query("""
      select count(b) > 0 from Booking b
      where b.pet.id = :petId
        and b.status <> :cancelled
        and b.scheduledAt < :endAt
        and b.scheduledEndAt > :startAt
      """)
  boolean existsActiveOverlapForPet(
      @org.springframework.data.repository.query.Param("petId") Long petId,
      @org.springframework.data.repository.query.Param("startAt") OffsetDateTime startAt,
      @org.springframework.data.repository.query.Param("endAt") OffsetDateTime endAt,
      @org.springframework.data.repository.query.Param("cancelled") BookingStatus cancelled
  );

  @org.springframework.data.jpa.repository.Query("""
      select count(b) > 0 from Booking b
      where b.service.id = :serviceId
        and b.status <> :cancelled
        and b.scheduledAt < :endAt
        and b.scheduledEndAt > :startAt
      """)
  boolean existsActiveOverlapForService(
      @org.springframework.data.repository.query.Param("serviceId") Long serviceId,
      @org.springframework.data.repository.query.Param("startAt") OffsetDateTime startAt,
      @org.springframework.data.repository.query.Param("endAt") OffsetDateTime endAt,
      @org.springframework.data.repository.query.Param("cancelled") BookingStatus cancelled
  );

  @org.springframework.data.jpa.repository.Query("""
      select count(b) > 0 from Booking b
      where b.assignedStaff.id = :staffId
        and b.status <> :cancelled
        and b.id <> :bookingId
        and b.scheduledAt < :endAt
        and b.scheduledEndAt > :startAt
      """)
  boolean existsActiveOverlapForStaff(
      @org.springframework.data.repository.query.Param("staffId") Long staffId,
      @org.springframework.data.repository.query.Param("bookingId") Long bookingId,
      @org.springframework.data.repository.query.Param("startAt") OffsetDateTime startAt,
      @org.springframework.data.repository.query.Param("endAt") OffsetDateTime endAt,
      @org.springframework.data.repository.query.Param("cancelled") BookingStatus cancelled
  );

  @org.springframework.data.jpa.repository.Query("""
      select b from Booking b
      where b.status <> :cancelled
        and b.scheduledAt < :to
        and b.scheduledEndAt > :from
      """)
  List<Booking> findActiveBetween(
      @org.springframework.data.repository.query.Param("from") OffsetDateTime from,
      @org.springframework.data.repository.query.Param("to") OffsetDateTime to,
      @org.springframework.data.repository.query.Param("cancelled") BookingStatus cancelled
  );
}
