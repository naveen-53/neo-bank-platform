package com.neo.account.repository;

import com.neo.account.domain.Account;
import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.dto.AccountRowMappers;
import com.neo.common.db.JdbcHelper;
import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class AccountRepository {

    private static final Set<String> SORT_COLUMNS = Set.of(
            "id", "user_id", "account_number", "account_type", "status", "balance", "created_at", "updated_at"
    );

    private static final String BASE_SELECT = """
            SELECT a.id, a.user_id, u.full_name AS owner_name, u.email AS owner_email,
                   a.account_number, a.account_type, a.status, a.balance, a.currency,
                   a.created_at, a.updated_at
            FROM accounts a
            JOIN users u ON u.id = a.user_id
            """;

    private final JdbcHelper jdbcHelper;

    public Long insert(Account account) {
        String sql = """
                INSERT INTO accounts (user_id, account_number, account_type, status, balance, currency)
                VALUES (:userId, :accountNumber, :accountType, :status, :balance, :currency)
                """;
        Map<String, Object> params = new HashMap<>();
        params.put("userId", account.getUserId());
        params.put("accountNumber", account.getAccountNumber());
        params.put("accountType", account.getAccountType().name());
        params.put("status", account.getStatus().name());
        params.put("balance", account.getBalance());
        params.put("currency", account.getCurrency());
        return jdbcHelper.insertAndReturnKey(sql, params, "id");
    }

    public Optional<Account> findById(Long id) {
        return jdbcHelper.queryOptional(BASE_SELECT + " WHERE a.id = ?", AccountRowMappers.ACCOUNT_ROW_MAPPER, id);
    }

    public Optional<Account> findByAccountNumber(String accountNumber) {
        return jdbcHelper.queryOptional(
                BASE_SELECT + " WHERE a.account_number = ?",
                AccountRowMappers.ACCOUNT_ROW_MAPPER,
                accountNumber
        );
    }

    public long countNonClosedAccountsByUserId(Long userId) {
        return jdbcHelper.count(
                "SELECT COUNT(*) FROM accounts WHERE user_id = ? AND status <> 'CLOSED'",
                userId
        );
    }

    public long countAllAccountsByUserId(Long userId) {
        return jdbcHelper.count("SELECT COUNT(*) FROM accounts WHERE user_id = ?", userId);
    }

    public PageResult<Account> findAllPaged(
            Long userId,
            AccountStatus status,
            AccountType type,
            PageRequest pageRequest
    ) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        Map<String, Object> params = new HashMap<>();

        if (userId != null) {
            where.append(" AND a.user_id = :userId");
            params.put("userId", userId);
        }
        if (status != null) {
            where.append(" AND a.status = :status");
            params.put("status", status.name());
        }
        if (type != null) {
            where.append(" AND a.account_type = :type");
            params.put("type", type.name());
        }

        String dataSql = BASE_SELECT + where;
        String countSql = "SELECT COUNT(*) FROM accounts a" + where;

        return jdbcHelper.queryPaged(
                dataSql, countSql, params, pageRequest, AccountRowMappers.ACCOUNT_ROW_MAPPER, SORT_COLUMNS, "id"
        );
    }

    public int update(Long id, AccountType type, AccountStatus status, String currency) {
        String sql = """
                UPDATE accounts
                SET account_type = :type,
                    status = :status,
                    currency = :currency,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("type", type.name());
        params.put("status", status.name());
        params.put("currency", currency);
        return jdbcHelper.updateNamed(sql, params);
    }

    public int updateBalance(Long id, BigDecimal newBalance) {
        String sql = """
                UPDATE accounts
                SET balance = :balance,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("balance", newBalance);
        return jdbcHelper.updateNamed(sql, params);
    }
}
