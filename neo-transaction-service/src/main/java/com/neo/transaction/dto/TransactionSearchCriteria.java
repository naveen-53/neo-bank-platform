package com.neo.transaction.dto;

import com.neo.transaction.domain.TransactionStatus;
import com.neo.transaction.domain.TransactionType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
public class TransactionSearchCriteria {
    private Long accountId;
    private TransactionType type;
    private TransactionStatus status;
    private String referenceNumber;
    private String keyword;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private Instant fromDate;
    private Instant toDate;
}
