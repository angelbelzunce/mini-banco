package com.minibanco.accounts.account;

import com.minibanco.accounts.TestcontainersConfiguration;
import com.minibanco.accounts.event.TransferEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@SpringBootTest
public class AccountIntegrationTest {

    @MockitoBean
    TransferEventPublisher transferEventPublisher;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    AccountService accountService;

    @BeforeEach
    void cleanDatabase(){
        accountRepository.deleteAll();
    }

    @Test
    void findAll_returnsOnlyOwnAccounts(){
        accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        accountRepository.save(new Account("Luis", new BigDecimal("50.00"), "luis"));

        Page<AccountResponse> result = accountService.findAll(PageRequest.of(0, 10), "ana");

        assertEquals(2, result.getTotalElements());
    }
}
