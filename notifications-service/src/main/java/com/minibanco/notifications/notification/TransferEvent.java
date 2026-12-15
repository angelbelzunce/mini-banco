package com.minibanco.notifications.notification;

public record TransferEvent(Long transferId, String senderUsername, String recipientUsername) {
}
