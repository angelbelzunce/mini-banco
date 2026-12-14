package com.minibanco.accounts.transfer;

import com.minibanco.accounts.TestcontainersConfiguration;
import com.minibanco.accounts.account.Account;
import com.minibanco.accounts.account.AccountAccessDeniedException;
import com.minibanco.accounts.account.AccountRepository;
import com.minibanco.accounts.account.InsufficientFundsException;
import com.minibanco.accounts.event.TransferEventPublisher;
import com.minibanco.accounts.outbox.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@SpringBootTest
public class TransferIntegrationTest {

    @MockitoBean
    TransferEventPublisher transferEventPublisher;

    @Autowired
    TransferService transferService;
    @Autowired
    AccountRepository accountRepository;
    @Autowired
    TransferRepository transferRepository;
    @Autowired
    OutboxEventRepository outboxEventRepository;

    @BeforeEach
    void cleanDatabase() {
        outboxEventRepository.deleteAll();
        transferRepository.deleteAll();
        accountRepository.deleteAll();
    }

    @Test
    void transfer_moveMoneyBetweenAccounts() {
        Account ana = accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        Account luis = accountRepository.save(new Account("Luis", new BigDecimal("50.00"), "luis"));

        transferService.transfer("key-1", new CreateTransferRequest(ana.getId(), luis.getId(), new BigDecimal("30.00"), TransferType.INTERNAL), "ana");

        assertEquals(new BigDecimal("70.00"), accountRepository.findById(ana.getId()).get().getBalance());
        assertEquals(new BigDecimal("80.00"), accountRepository.findById(luis.getId()).get().getBalance());

    }

    @Test
    void transfer_withSameIdempotencyKey_movesOnlyOnce() {
        Account ana = accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        Account luis = accountRepository.save(new Account("Luis", new BigDecimal("50.00"), "luis"));


        transferService.transfer("same-key", new CreateTransferRequest(ana.getId(), luis.getId(), new BigDecimal("30.00"), TransferType.INTERNAL), "ana");
        transferService.transfer("same-key", new CreateTransferRequest(ana.getId(), luis.getId(), new BigDecimal("30.00"), TransferType.INTERNAL), "ana");


        assertEquals(1, transferRepository.count());
        assertEquals(new BigDecimal("70.00"), accountRepository.findById(ana.getId()).get().getBalance());

    }

    @Test
    void transfer_concurrentDebits_onlyOneSucceeds() throws InterruptedException {
        Account ana = accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        Account luis = accountRepository.save(new Account("Luis", new BigDecimal("0.00"), "luis"));


        Thread t1 = new Thread(() -> {
            try {
                transferService.transfer("key-1", new CreateTransferRequest(ana.getId(), luis.getId(), new BigDecimal("60.00"), TransferType.INTERNAL), "ana");
            } catch (Exception e) {
                // expected: one of the two threads fails
            }
        });

        Thread t2 = new Thread(() -> {
            try {
                transferService.transfer("key-2", new CreateTransferRequest(ana.getId(), luis.getId(), new BigDecimal("60.00"), TransferType.INTERNAL), "ana");
            } catch (Exception e) {
                // expected: one of the two threads fails
            }
        });

        t1.start();
        t2.start();

        t1.join();
        t2.join();

        assertEquals(1, transferRepository.count());
        assertEquals(new BigDecimal("40.00"), accountRepository.findById(ana.getId()).get().getBalance());
        assertEquals(1, outboxEventRepository.count());
    }

    @Test
    void transfer_whenExternal_debitsAmountPlusCommission() {

        Account ana = accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        Account luis = accountRepository.save(new Account("Luis", new BigDecimal("50.00"), "luis"));

        transferService.transfer("external-key", new CreateTransferRequest(ana.getId(), luis.getId(), new BigDecimal("50.00"), TransferType.EXTERNAL), "ana");

        assertEquals(new BigDecimal("49.50"), accountRepository.findById(ana.getId()).get().getBalance());
        assertEquals(new BigDecimal("100.00"), accountRepository.findById(luis.getId()).get().getBalance());
    }

    @Test
    void transfer_whenBalanceDoesNotCoverCommission_throwsInsufficientFundsException() {
        Account ana = accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        Account luis = accountRepository.save(new Account("Luis", new BigDecimal("50.00"), "luis"));

        assertThrows(InsufficientFundsException.class,
                () -> transferService.transfer("insufficient-funds-key",
                        new CreateTransferRequest(ana.getId(), luis.getId(), new BigDecimal("100.00"), TransferType.EXTERNAL), "ana"));
        assertEquals(new BigDecimal("100.00"), accountRepository.findById(ana.getId()).get().getBalance());
        assertEquals(new BigDecimal("50.00"), accountRepository.findById(luis.getId()).get().getBalance());
        assertEquals(0, transferRepository.count());

    }

    @Test
    void transfer_whenUserIsNotOwner_throwsAccountAccessDeniedException() {
        Account ana = accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        Account luis = accountRepository.save(new Account("Luis", new BigDecimal("50.00"), "luis"));

        assertThrows(AccountAccessDeniedException.class,
                () -> transferService.transfer("test-key",
                        new CreateTransferRequest(ana.getId(), luis.getId(), new BigDecimal("30.00"), TransferType.EXTERNAL), "luis"));
        assertEquals(new BigDecimal("100.00"), accountRepository.findById(ana.getId()).get().getBalance());
        assertEquals(new BigDecimal("50.00"), accountRepository.findById(luis.getId()).get().getBalance());
        assertEquals(0, transferRepository.count());
    }

    @Test
    void transfer_whenSameKeyAndDifferentUsers_createsBothTransfers() {
        Account ana = accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        Account luis = accountRepository.save(new Account("Luis", new BigDecimal("100.00"), "luis"));

        transferService.transfer(
                "test-key",
                new CreateTransferRequest(
                        ana.getId(),
                        luis.getId(),
                        new BigDecimal("20.00"),
                        TransferType.INTERNAL),
                "ana");

        transferService.transfer(
                "test-key",
                new CreateTransferRequest(
                        luis.getId(),
                        ana.getId(),
                        new BigDecimal("10.00"),
                        TransferType.INTERNAL),
                "luis");

        assertEquals(new BigDecimal("90.00"), accountRepository.findById(ana.getId()).get().getBalance());
        assertEquals(new BigDecimal("110.00"), accountRepository.findById(luis.getId()).get().getBalance());
        assertEquals(2, transferRepository.count());
    }
}
