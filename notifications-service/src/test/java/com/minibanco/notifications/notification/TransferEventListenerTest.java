package com.minibanco.notifications.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class TransferEventListenerTest {

    @Mock
    NotificationService notificationService;

    TransferEventListener transferEventListener;

    @BeforeEach
    void setUp(){
        transferEventListener = new TransferEventListener(notificationService, JsonMapper.builder().build());
    }

    @Test
    void onTransfer_savesNotificationForSenderAndRecipient() {
        transferEventListener.onTransfer("{\"transferId\":42,\"senderUsername\":\"ana\",\"recipientUsername\":\"luis\"}");

        verify(notificationService).saveIfAbsent(42L, "ana", "You sent a transfer");
        verify(notificationService).saveIfAbsent(42L, "luis", "You received a transfer");
    }
}
