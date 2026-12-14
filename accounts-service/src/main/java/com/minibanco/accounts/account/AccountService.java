package com.minibanco.accounts.account;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class AccountService {

    private final AccountRepository accountRepository;

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public AccountResponse create(CreateAccountRequest request, String ownerUsername) {

        Account account = new Account(request.holder(), request.initialBalance(), ownerUsername);

        Account savedAccount = accountRepository.save(account);

        return AccountResponse.from(savedAccount);
    }

    public AccountResponse findById(Long id, String ownerUsername) {

        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new AccountNotFoundException(id));

        if (!account.getOwnerUsername().equals(ownerUsername)) {
            throw new AccountAccessDeniedException();
        }

        return AccountResponse.from(account);
    }

    public Page<AccountResponse> findAll(Pageable pageable, String ownerUsername) {

        return accountRepository.findByOwnerUsername(ownerUsername, pageable)
                .map(AccountResponse::from);
    }
}
