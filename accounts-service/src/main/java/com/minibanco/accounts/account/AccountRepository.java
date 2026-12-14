package com.minibanco.accounts.account;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

// No @Repository needed, Spring detects interfaces that extend JpaRepository
public interface AccountRepository extends JpaRepository<Account, Long> {

    Page<Account> findByOwnerUsername(String ownerUsername, Pageable pageable);
}
