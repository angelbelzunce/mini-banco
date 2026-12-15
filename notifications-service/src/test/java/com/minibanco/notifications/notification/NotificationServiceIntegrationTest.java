package com.minibanco.notifications.notification;

import com.minibanco.notifications.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@SpringBootTest
public class NotificationServiceIntegrationTest {

    @Autowired
    NotificationService notificationService;

    @Autowired
    NotificationRepository notificationRepository;

    @BeforeEach
    void cleanDatabase() {
        notificationRepository.deleteAll();
    }

    @Test
    void saveIfAbsent_storesNotificationForUser(){
        notificationService.saveIfAbsent(42L, "ana", "You sent a transfer");

        List<Notification> notifications = notificationRepository.findAll();
        assertEquals(1, notifications.size());
        assertEquals("ana", notifications.getFirst().getUsername());
    }

    @Test
    void saveIfAbsent_whenSameTransferAndUser_storesOnlyOne(){
        notificationService.saveIfAbsent(42L, "ana", "You sent a transfer");
        notificationService.saveIfAbsent(42L, "ana", "You sent a transfer");

        assertEquals(1, notificationRepository.count());

    }

    @Test
    void findAll_returnsOnlyOwnAccounts(){
        notificationService.saveIfAbsent(1L, "ana", "You sent a transfer");
        notificationService.saveIfAbsent(1L, "luis", "You received a transfer");

        List<NotificationResponse> result = notificationService.findAll("ana");

        assertEquals(1, result.size());
    }
}
