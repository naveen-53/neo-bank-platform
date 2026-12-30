package com.neo.transaction.service;

import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.common.error.BadRequestException;
import com.neo.common.error.BankException;
import com.neo.common.error.ResourceNotFoundException;
import com.neo.transaction.client.AccountClient;
import com.neo.transaction.domain.Transaction;
import com.neo.transaction.domain.TransactionStatus;
import com.neo.transaction.domain.TransactionType;
import com.neo.transaction.dto.AccountDto;
import com.neo.transaction.dto.CreateTransactionRequest;
import com.neo.transaction.dto.TransactionResponse;
import com.neo.transaction.dto.TransactionSearchCriteria;
import com.neo.transaction.dto.TransactionSummaryItem;
import com.neo.transaction.dto.UpdateTransactionDetailsRequest;
import com.neo.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountClient accountClient;

    public TransactionResponse debit(CreateTransactionRequest request) {
        return executeTransaction(TransactionType.DEBIT, request);
    }

    public TransactionResponse credit(CreateTransactionRequest request) {
        return executeTransaction(TransactionType.CREDIT, request);
    }

    private TransactionResponse executeTransaction(TransactionType type, CreateTransactionRequest request) {
        BigDecimal amount = normalize(request.getAmount());
        AccountDto account = accountClient.getAccount(request.getAccountId());
        BigDecimal balanceBefore = normalize(account.getBalance());
        String currency = normalizeCurrency(request.getCurrency(), account.getCurrency());
        String reference = (request.getReferenceNumber() == null || request.getReferenceNumber().isBlank())
                ? generateReference()
                : request.getReferenceNumber().trim();
        String description = (request.getDescription() == null || request.getDescription().isBlank())
                ? type.name() + " transaction"
                : request.getDescription().trim();

        try {
            AccountDto updated = accountClient.adjustBalance(account.getId(), type.name(), amount);
            BigDecimal balanceAfter = normalize(updated.getBalance());

            Transaction tx = Transaction.builder()
                    .accountId(account.getId())
                    .transactionType(type)
                    .amount(amount)
                    .currency(currency)
                    .balanceBefore(balanceBefore)
                    .balanceAfter(balanceAfter)
                    .referenceNumber(reference)
                    .description(description)
                    .status(TransactionStatus.COMPLETED)
                    .build();

            Long id = transactionRepository.insert(tx);
            log.info("{} transaction id={} completed (accountId={}, amount={}, newBalance={})",
                    type, id, account.getId(), amount, balanceAfter);
            return TransactionResponse.from(requireById(id));
        } catch (BankException ex) {
            Transaction failed = Transaction.builder()
                    .accountId(account.getId())
                    .transactionType(type)
                    .amount(amount)
                    .currency(currency)
                    .balanceBefore(balanceBefore)
                    .balanceAfter(balanceBefore)
                    .referenceNumber(reference)
                    .description(description)
                    .status(TransactionStatus.FAILED)
                    .failureReason(ex.getMessage())
                    .build();
            transactionRepository.insert(failed);
            log.warn("{} transaction failed (accountId={}, amount={}): {}",
                    type, account.getId(), amount, ex.getMessage());
            throw ex;
        }
    }

    public TransactionResponse getById(Long id) {
        return TransactionResponse.from(requireById(id));
    }

    public TransactionResponse getByIdAndType(Long id, TransactionType type) {
        Transaction tx = transactionRepository.findByIdAndType(id, type)
                .orElseThrow(() -> new ResourceNotFoundException(
                        type.name() + " transaction not found with id: " + id));
        return TransactionResponse.from(tx);
    }

    public PageResult<TransactionResponse> listByType(
            TransactionType type,
            Long accountId,
            TransactionStatus status,
            PageRequest pageRequest
    ) {
        TransactionSearchCriteria criteria = TransactionSearchCriteria.builder()
                .type(type)
                .accountId(accountId)
                .status(status)
                .build();
        return search(criteria, pageRequest);
    }

    public PageResult<TransactionResponse> getHistoryByAccount(Long accountId, PageRequest pageRequest) {
        TransactionSearchCriteria criteria = TransactionSearchCriteria.builder()
                .accountId(accountId)
                .build();
        return search(criteria, pageRequest);
    }

    public PageResult<TransactionResponse> search(TransactionSearchCriteria criteria, PageRequest pageRequest) {
        PageResult<Transaction> page = transactionRepository.search(criteria, pageRequest);
        return new PageResult<>(
                page.content().stream().map(TransactionResponse::from).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages()
        );
    }

    @Transactional
    public TransactionResponse updateDetails(
            Long id,
            TransactionType expectedType,
            UpdateTransactionDetailsRequest request
    ) {
        Transaction existing = expectedType == null
                ? requireById(id)
                : transactionRepository.findByIdAndType(id, expectedType)
                        .orElseThrow(() -> new ResourceNotFoundException(
                                expectedType.name() + " transaction not found with id: " + id));

        String ref = (request.getReferenceNumber() == null || request.getReferenceNumber().isBlank())
                ? existing.getReferenceNumber()
                : request.getReferenceNumber().trim();

        transactionRepository.updateDetails(id, request.getDescription().trim(), ref);
        log.info("Updated transaction id={} details", id);
        return TransactionResponse.from(requireById(id));
    }

    @Transactional
    public TransactionResponse reverse(Long id, TransactionType expectedType) {
        Transaction original = expectedType == null
                ? requireById(id)
                : transactionRepository.findByIdAndType(id, expectedType)
                        .orElseThrow(() -> new ResourceNotFoundException(
                                expectedType.name() + " transaction not found with id: " + id));

        if (original.getStatus() != TransactionStatus.COMPLETED) {
            throw new BadRequestException(
                    "Only COMPLETED transactions can be reversed (current status: " + original.getStatus() + ")"
            );
        }

        TransactionType reversalType = original.getTransactionType() == TransactionType.DEBIT
                ? TransactionType.CREDIT
                : TransactionType.DEBIT;

        AccountDto currentAccount = accountClient.getAccount(original.getAccountId());
        BigDecimal balanceBefore = normalize(currentAccount.getBalance());
        AccountDto updatedAccount = accountClient.adjustBalance(
                original.getAccountId(), reversalType.name(), original.getAmount()
        );
        BigDecimal balanceAfter = normalize(updatedAccount.getBalance());

        Transaction reversal = Transaction.builder()
                .accountId(original.getAccountId())
                .transactionType(reversalType)
                .amount(original.getAmount())
                .currency(original.getCurrency())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceNumber(generateReference())
                .description("Reversal of " + original.getTransactionType() + " #" + original.getId())
                .status(TransactionStatus.COMPLETED)
                .originalTransactionId(original.getId())
                .build();

        Long reversalId = transactionRepository.insert(reversal);
        transactionRepository.markReversed(original.getId(), reversalId);

        log.info("Reversed transaction id={} with compensating {} id={}", original.getId(), reversalType, reversalId);
        return TransactionResponse.from(requireById(reversalId));
    }

    public List<TransactionSummaryItem> getSummary() {
        return transactionRepository.getSummary();
    }

    private Transaction requireById(Long id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found with id: " + id));
    }

    private BigDecimal normalize(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    private String normalizeCurrency(String requested, String fallback) {
        if (requested != null && !requested.isBlank()) return requested.trim().toUpperCase();
        if (fallback != null && !fallback.isBlank()) return fallback.trim().toUpperCase();
        return "INR";
    }

    private String generateReference() {
        return "TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
