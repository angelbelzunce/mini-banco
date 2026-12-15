package com.minibanco.accounts.transfer;

import com.minibanco.accounts.account.Account;
import com.minibanco.accounts.account.AccountAccessDeniedException;
import com.minibanco.accounts.account.AccountNotFoundException;
import com.minibanco.accounts.account.AccountRepository;
import com.minibanco.accounts.commission.CommissionStrategy;
import com.minibanco.accounts.outbox.OutboxEvent;
import com.minibanco.accounts.outbox.OutboxEventRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final OutboxEventRepository outboxEventRepository;

    private final List<CommissionStrategy> commissionStrategies;


    public TransferService(AccountRepository accountRepository, TransferRepository transferRepository,
                           List<CommissionStrategy> commissionStrategies, OutboxEventRepository outboxEventRepository) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.outboxEventRepository = outboxEventRepository;

        this.commissionStrategies = commissionStrategies;
    }

    @Transactional
    public TransferResponse transfer(String idempotencyKey, CreateTransferRequest request, String username) {
        // Same key as before: return the first result, don't move the money again
        Optional<Transfer> existing = transferRepository.findByIdempotencyKeyAndUsername(idempotencyKey, username);
        if (existing.isPresent()) {
            return TransferResponse.from(existing.get());
        }

        Account source = accountRepository.findById(request.sourceAccountId()).orElseThrow(() -> new AccountNotFoundException(request.sourceAccountId()));

        if (!source.getOwnerUsername().equals(username)){
            throw new AccountAccessDeniedException();
        }

        Account target = accountRepository.findById(request.targetAccountId()).orElseThrow(() -> new AccountNotFoundException(request.targetAccountId()));

        BigDecimal commission = findStrategy(request.transferType()).calculate(request.amount());

        // The source account also pays the commission
        source.debit(request.amount().add(commission));
        target.credit(request.amount());

        Transfer transfer = new Transfer(
                username,
                request.sourceAccountId(),
                request.targetAccountId(),
                request.amount(),
                idempotencyKey,
                LocalDateTime.now(),
                "COMPLETED");

        Transfer savedTransfer;
        try {
            savedTransfer = transferRepository.save(transfer);
        } catch (DataIntegrityViolationException e) {

            throw new DuplicateIdempotencyKeyException();
        }

        TransferResponse saved = TransferResponse.from(savedTransfer);
        outboxEventRepository.save(new OutboxEvent(saved.id(), source.getOwnerUsername(), target.getOwnerUsername(), LocalDateTime.now()));
        return saved;

    }

    public TransferResponse findById(Long id, String username) {
        Transfer transfer = transferRepository.findById(id)
                .orElseThrow(() -> new TransferNotFoundException(id));

        if (transfer.getUsername().equals(username)){
            return TransferResponse.from(transfer);
        }

        Account target = accountRepository.findById(transfer.getTargetAccountId())
                .orElseThrow(() -> new AccountNotFoundException(transfer.getTargetAccountId()));

        if (target.getOwnerUsername().equals(username)){
            return TransferResponse.from(transfer);

        }

        throw new TransferAccessDeniedException();
    }

    private CommissionStrategy findStrategy(TransferType transferType) {

        for (CommissionStrategy strategy : commissionStrategies) {
            if (strategy.supports() == transferType) {
                return strategy;
            }
        }
        throw new IllegalStateException("No commission strategy for type " + transferType);
    }
}
