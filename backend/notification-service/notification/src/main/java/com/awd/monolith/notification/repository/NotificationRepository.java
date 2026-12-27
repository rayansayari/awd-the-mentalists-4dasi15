package com.awd.monolith.notification.repository;

import com.awd.monolith.notification.entity.Notification;
import com.awd.monolith.notification.entity.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link Notification} entities.
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Notification> findByUserIdAndStatusNotOrderByCreatedAtDesc(Long userId, NotificationStatus status);

    List<Notification> findAllByOrderByCreatedAtDesc();

    long countByUserIdAndStatusNot(Long userId, NotificationStatus status);

    boolean existsByEventIdAndUserId(String eventId, Long userId);
}
