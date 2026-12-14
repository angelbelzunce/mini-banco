package com.minibanco.accounts.transfer;

public class AccountAccessDeniedException extends RuntimeException {
    public AccountAccessDeniedException() {
        super("User is not the owner of this account");
    }
}
