package com.minibanco.notifications.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByTransferIdAndUsername(Long transferId, String username);

    List<Notification> findByUsername(String username);
}
