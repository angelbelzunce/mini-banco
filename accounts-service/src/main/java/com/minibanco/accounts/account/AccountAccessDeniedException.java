package com.minibanco.accounts.account;

public class AccountAccessDeniedException extends RuntimeException {
    public AccountAccessDeniedException() {
        super("User is not the owner of this account");
    }
}
