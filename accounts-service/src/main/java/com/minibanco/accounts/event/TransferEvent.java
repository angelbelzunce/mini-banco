package com.minibanco.accounts.event;

public record TransferEvent(Long transferId, String senderUsername, String recipientUsername) {
}
