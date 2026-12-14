package com.minibanco.accounts.transfer;

public class TransferAccessDeniedException extends RuntimeException {
    public TransferAccessDeniedException() {
        super("User is not part of this transfer");
    }
}
