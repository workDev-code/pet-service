package com.example.petservice.notification;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
  List<Notification> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

  long countByUserIdAndReadAtIsNull(Long userId);

  @Modifying
  @Query("""
      update Notification n
      set n.readAt = :readAt
      where n.userId = :userId and n.id = :id and n.readAt is null
      """)
  int markRead(@Param("userId") Long userId, @Param("id") Long id, @Param("readAt") OffsetDateTime readAt);

  @Modifying
  @Query("update Notification n set n.readAt = :readAt where n.userId = :userId and n.readAt is null")
  int markAllRead(@Param("userId") Long userId, @Param("readAt") OffsetDateTime readAt);
}
