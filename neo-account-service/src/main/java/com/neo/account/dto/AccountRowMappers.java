package com.neo.account.dto;

import com.neo.account.domain.Account;
import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.domain.LedgerEntry;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;

/**
 * Reusable RowMapper definitions converting JDBC ResultSet rows into domain objects.
 */
public final class AccountRowMappers {

    private AccountRowMappers() {
    }

    public static final RowMapper<Account> ACCOUNT_MAPPER = (rs, rowNum) -> Account.builder()
            .id(rs.getLong("id"))
            .accountNumber(rs.getString("account_number"))
            .holderName(rs.getString("holder_name"))
            .email(rs.getString("email"))
            .accountType(AccountType.valueOf(rs.getString("account_type")))
            .status(AccountStatus.valueOf(rs.getString("status")))
            .balance(rs.getBigDecimal("balance"))
            .currency(rs.getString("currency"))
            .createdAt(toInstant(rs.getTimestamp("created_at")))
            .updatedAt(toInstant(rs.getTimestamp("updated_at")))
            .build();

    public static final RowMapper<LedgerEntry> LEDGER_MAPPER = (rs, rowNum) -> LedgerEntry.builder()
            .id(rs.getLong("id"))
            .accountId(rs.getLong("account_id"))
            .entryType(rs.getString("entry_type"))
            .amount(rs.getBigDecimal("amount"))
            .balanceAfter(rs.getBigDecimal("balance_after"))
            .description(rs.getString("description"))
            .createdAt(toInstant(rs.getTimestamp("created_at")))
            .build();

    private static Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
