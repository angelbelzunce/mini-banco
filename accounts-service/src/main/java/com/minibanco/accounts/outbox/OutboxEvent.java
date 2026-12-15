package com.minibanco.accounts.outbox;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long transferId;

    @Column(nullable = false)
    private String senderUsername;

    @Column(nullable = false)
    private String recipientUsername;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime sentAt;

    protected OutboxEvent() {
    }

    public OutboxEvent(Long transferId, String senderUsername, String recipientUsername, LocalDateTime createdAt) {
        this.transferId = transferId;
        this.senderUsername = senderUsername;
        this.recipientUsername = recipientUsername;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getTransferId() {
        return transferId;
    }

    public String getSenderUsername() {
        return senderUsername;
    }

    public String getRecipientUsername() {
        return recipientUsername;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void markAsSent(LocalDateTime sentAt){
        this.sentAt = sentAt;
    }
}
