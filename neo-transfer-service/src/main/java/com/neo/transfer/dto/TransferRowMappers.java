package com.neo.transfer.dto;

import com.neo.transfer.domain.Transfer;
import com.neo.transfer.domain.TransferStatus;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;

public final class TransferRowMappers {

    private TransferRowMappers() {
    }

    public static final RowMapper<Transfer> TRANSFER_MAPPER = (rs, rowNum) -> Transfer.builder()
            .id(rs.getLong("id"))
            .fromAccountId(rs.getLong("from_account_id"))
            .toAccountId(rs.getLong("to_account_id"))
            .amount(rs.getBigDecimal("amount"))
            .currency(rs.getString("currency"))
            .description(rs.getString("description"))
            .status(TransferStatus.valueOf(rs.getString("status")))
            .failureReason(rs.getString("failure_reason"))
            .createdAt(toInstant(rs.getTimestamp("created_at")))
            .updatedAt(toInstant(rs.getTimestamp("updated_at")))
            .build();

    public static final RowMapper<TransferSummaryItem> SUMMARY_MAPPER = (rs, rowNum) -> TransferSummaryItem.builder()
            .status(rs.getString("status"))
            .transferCount(rs.getLong("transfer_count"))
            .totalAmount(rs.getBigDecimal("total_amount"))
            .build();

    private static Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
