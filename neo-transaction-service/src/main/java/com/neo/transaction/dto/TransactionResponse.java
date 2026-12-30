package com.neo.transaction.dto;

import com.neo.transaction.domain.Transaction;
import com.neo.transaction.domain.TransactionStatus;
import com.neo.transaction.domain.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionResponse {
    private Long id;
    private Long accountId;
    private TransactionType transactionType;
    private BigDecimal amount;
    private String currency;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private String referenceNumber;
    private String description;
    private TransactionStatus status;
    private String failureReason;
    private Long originalTransactionId;
    private Long reversedById;
    private Instant reversedAt;
    private Instant createdAt;
    private Instant updatedAt;

    public static TransactionResponse from(Transaction tx) {
        return TransactionResponse.builder()
                .id(tx.getId())
                .accountId(tx.getAccountId())
                .transactionType(tx.getTransactionType())
                .amount(tx.getAmount())
                .currency(tx.getCurrency())
                .balanceBefore(tx.getBalanceBefore())
                .balanceAfter(tx.getBalanceAfter())
                .referenceNumber(tx.getReferenceNumber())
                .description(tx.getDescription())
                .status(tx.getStatus())
                .failureReason(tx.getFailureReason())
                .originalTransactionId(tx.getOriginalTransactionId())
                .reversedById(tx.getReversedById())
                .reversedAt(tx.getReversedAt())
                .createdAt(tx.getCreatedAt())
                .updatedAt(tx.getUpdatedAt())
                .build();
    }
}
