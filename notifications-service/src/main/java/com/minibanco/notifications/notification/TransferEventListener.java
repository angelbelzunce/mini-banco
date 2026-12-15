package com.minibanco.notifications.notification;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TransferEventListener {

    private final NotificationService notificationService;

    private final JsonMapper jsonMapper;

    public TransferEventListener(NotificationService notificationService, JsonMapper jsonMapper) {
        this.notificationService = notificationService;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = "transfers")
    public void onTransfer(String message) {
        TransferEvent transferEvent = jsonMapper.readValue(message, TransferEvent.class);

        notificationService.saveIfAbsent(transferEvent.transferId(), transferEvent.senderUsername(), "You sent a transfer");
        notificationService.saveIfAbsent(transferEvent.transferId(), transferEvent.recipientUsername(), "You received a transfer");
    }
}
