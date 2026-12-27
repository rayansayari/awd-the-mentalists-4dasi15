package com.awd.monolith.notification.repository;

import com.awd.monolith.notification.entity.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link NotificationLog} entities.
 */
public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    List<NotificationLog> findByNotificationIdOrderByAttemptedAtDesc(Long notificationId);

    void deleteByNotificationId(Long notificationId);
}
