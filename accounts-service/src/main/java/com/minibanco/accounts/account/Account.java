package com.minibanco.accounts.account;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String holder;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Column(nullable = false)
    private String ownerUsername;

    // Optimistic locking: rejects concurrent updates on the same account
    @Version
    private Long version;

    protected Account() {
    }

    public Account(String holder, BigDecimal initialBalance, String ownerUsername) {
        this.holder = holder;
        this.balance = initialBalance;
        this.ownerUsername = ownerUsername;
    }

    public void debit(BigDecimal amount){
        if (balance.compareTo(amount) < 0){
            throw new InsufficientFundsException(id);
        }
        balance = balance.subtract(amount);
    }

    public void credit(BigDecimal amount){
        if (amount.compareTo(new BigDecimal("0.00")) <= 0){
            throw new IllegalArgumentException("Amount must be positive");
        }
        balance = balance.add(amount);
    }

    public Long getId() {
        return id;
    }

    public String getHolder() {
        return holder;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public Long getVersion() {
        return version;
    }
}
