package com.neo.transaction.dto;

import com.neo.transaction.domain.Transaction;
import com.neo.transaction.domain.TransactionStatus;
import com.neo.transaction.domain.TransactionType;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;

public final class TransactionRowMappers {

    private TransactionRowMappers() {
    }

    public static final RowMapper<Transaction> TRANSACTION_ROW_MAPPER = (rs, rowNum) -> Transaction.builder()
            .id(rs.getLong("id"))
            .accountId(rs.getLong("account_id"))
            .transactionType(TransactionType.valueOf(rs.getString("transaction_type")))
            .amount(rs.getBigDecimal("amount"))
            .currency(rs.getString("currency"))
            .balanceBefore(rs.getBigDecimal("balance_before"))
            .balanceAfter(rs.getBigDecimal("balance_after"))
            .referenceNumber(rs.getString("reference_number"))
            .description(rs.getString("description"))
            .status(TransactionStatus.valueOf(rs.getString("status")))
            .failureReason(rs.getString("failure_reason"))
            .originalTransactionId(getNullableLong(rs, "original_transaction_id"))
            .reversedById(getNullableLong(rs, "reversed_by_id"))
            .reversedAt(toInstant(rs.getTimestamp("reversed_at")))
            .createdAt(toInstant(rs.getTimestamp("created_at")))
            .updatedAt(toInstant(rs.getTimestamp("updated_at")))
            .build();

    public static final RowMapper<TransactionSummaryItem> SUMMARY_ROW_MAPPER = (rs, rowNum) ->
            TransactionSummaryItem.builder()
                    .transactionType(rs.getString("transaction_type"))
                    .status(rs.getString("status"))
                    .transactionCount(rs.getLong("tx_count"))
                    .totalAmount(rs.getBigDecimal("total_amount"))
                    .build();

    private static Long getNullableLong(java.sql.ResultSet rs, String col) throws java.sql.SQLException {
        long val = rs.getLong(col);
        return rs.wasNull() ? null : val;
    }

    private static Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
