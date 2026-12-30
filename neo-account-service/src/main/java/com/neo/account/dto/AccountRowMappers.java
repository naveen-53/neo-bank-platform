package com.neo.account.dto;

import com.neo.account.domain.Account;
import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;

public final class AccountRowMappers {

    private AccountRowMappers() {
    }

    public static final RowMapper<Account> ACCOUNT_ROW_MAPPER = (rs, rowNum) -> Account.builder()
            .id(rs.getLong("id"))
            .userId(rs.getLong("user_id"))
            .ownerName(rs.getString("owner_name"))
            .ownerEmail(rs.getString("owner_email"))
            .accountNumber(rs.getString("account_number"))
            .accountType(AccountType.valueOf(rs.getString("account_type")))
            .status(AccountStatus.valueOf(rs.getString("status")))
            .balance(rs.getBigDecimal("balance"))
            .currency(rs.getString("currency"))
            .createdAt(toInstant(rs.getTimestamp("created_at")))
            .updatedAt(toInstant(rs.getTimestamp("updated_at")))
            .build();

    private static Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
