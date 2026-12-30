package com.example.petservice.booking;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Getter
@Setter
@Entity
@Table(name = "booking_events")
public class BookingEvent {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "booking_id", nullable = false)
  private Long bookingId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private BookingEventType type;

  @Enumerated(EnumType.STRING)
  @Column(name = "from_status")
  private BookingStatus fromStatus;

  @Enumerated(EnumType.STRING)
  @Column(name = "to_status")
  private BookingStatus toStatus;

  @Column(name = "actor_user_id")
  private Long actorUserId;

  @Column(name = "actor_name", nullable = false)
  private String actorName;

  @Column(name = "actor_role")
  private String actorRole;

  @Column(name = "staff_user_id")
  private Long staffUserId;

  @Column(name = "staff_name")
  private String staffName;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;
}
