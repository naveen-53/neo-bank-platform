package com.neo.transaction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionSummaryItem {
    private String transactionType;
    private String status;
    private long transactionCount;
    private BigDecimal totalAmount;
}
