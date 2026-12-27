package com.neo.account.repository;

import com.neo.account.domain.Account;
import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.domain.LedgerEntry;
import com.neo.account.dto.AccountRowMappers;
import com.neo.common.db.JdbcHelper;
import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Data access layer for accounts and ledger_entries built entirely on JdbcHelper.
 */
@Repository
@RequiredArgsConstructor
public class AccountRepository {

    private static final Set<String> ACCOUNT_SORT_COLUMNS = Set.of(
            "id", "account_number", "holder_name", "balance", "status", "account_type", "created_at"
    );

    private static final Set<String> LEDGER_SORT_COLUMNS = Set.of(
            "id", "entry_type", "amount", "created_at"
    );

    private final JdbcHelper jdbcHelper;

    public Long insert(Account account) {
        String sql = """
                INSERT INTO accounts (account_number, holder_name, email, account_type, status, balance, currency)
                VALUES (:accountNumber, :holderName, :email, :accountType, :status, :balance, :currency)
                """;
        Map<String, Object> params = Map.of(
                "accountNumber", account.getAccountNumber(),
                "holderName", account.getHolderName(),
                "email", account.getEmail(),
                "accountType", account.getAccountType().name(),
                "status", account.getStatus().name(),
                "balance", account.getBalance(),
                "currency", account.getCurrency()
        );
        return jdbcHelper.insertAndReturnKey(sql, params, "id");
    }

    public int[] batchInsert(List<Account> accounts) {
        String sql = """
                INSERT INTO accounts (account_number, holder_name, email, account_type, status, balance, currency)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        return jdbcHelper.batchUpdate(sql, accounts, (ps, account) -> {
            try {
                ps.setString(1, account.getAccountNumber());
                ps.setString(2, account.getHolderName());
                ps.setString(3, account.getEmail());
                ps.setString(4, account.getAccountType().name());
                ps.setString(5, account.getStatus().name());
                ps.setBigDecimal(6, account.getBalance());
                ps.setString(7, account.getCurrency());
            } catch (SQLException ex) {
                throw new IllegalStateException("Failed to bind batch insert parameters", ex);
            }
        });
    }

    public Optional<Account> findById(Long id) {
        String sql = "SELECT * FROM accounts WHERE id = ?";
        return jdbcHelper.queryOptional(sql, AccountRowMappers.ACCOUNT_MAPPER, id);
    }

    public Optional<Account> findByAccountNumber(String accountNumber) {
        String sql = "SELECT * FROM accounts WHERE account_number = ?";
        return jdbcHelper.queryOptional(sql, AccountRowMappers.ACCOUNT_MAPPER, accountNumber);
    }

    public PageResult<Account> findAllPaged(AccountStatus status, AccountType type, PageRequest pageRequest) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        Map<String, Object> params = new HashMap<>();

        if (status != null) {
            where.append(" AND status = :status");
            params.put("status", status.name());
        }
        if (type != null) {
            where.append(" AND account_type = :type");
            params.put("type", type.name());
        }

        String baseSql = "SELECT * FROM accounts" + where;
        String countSql = "SELECT COUNT(*) FROM accounts" + where;
        return jdbcHelper.queryPaged(
                baseSql, countSql, params, pageRequest,
                AccountRowMappers.ACCOUNT_MAPPER, ACCOUNT_SORT_COLUMNS, "id"
        );
    }

    public void updateDetails(Long id, String holderName, String email) {
        String sql = """
                UPDATE accounts
                SET holder_name = ?, email = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        jdbcHelper.updateExpectingOne(sql, "Account not found with id: " + id, holderName, email, id);
    }

    public void updateStatus(Long id, AccountStatus status) {
        String sql = """
                UPDATE accounts
                SET status = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        jdbcHelper.updateExpectingOne(sql, "Account not found with id: " + id, status.name(), id);
    }

    public void updateBalance(Long id, BigDecimal newBalance) {
        String sql = """
                UPDATE accounts
                SET balance = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        jdbcHelper.updateExpectingOne(sql, "Account not found with id: " + id, newBalance, id);
    }

    public boolean existsById(Long id) {
        return jdbcHelper.exists("SELECT COUNT(*) FROM accounts WHERE id = ?", id);
    }

    public Long insertLedgerEntry(LedgerEntry entry) {
        String sql = """
                INSERT INTO ledger_entries (account_id, entry_type, amount, balance_after, description)
                VALUES (:accountId, :entryType, :amount, :balanceAfter, :description)
                """;
        Map<String, Object> params = Map.of(
                "accountId", entry.getAccountId(),
                "entryType", entry.getEntryType(),
                "amount", entry.getAmount(),
                "balanceAfter", entry.getBalanceAfter(),
                "description", entry.getDescription()
        );
        return jdbcHelper.insertAndReturnKey(sql, params, "id");
    }

    public PageResult<LedgerEntry> findLedgerByAccountPaged(Long accountId, PageRequest pageRequest) {
        String baseSql = "SELECT * FROM ledger_entries WHERE account_id = :accountId";
        String countSql = "SELECT COUNT(*) FROM ledger_entries WHERE account_id = :accountId";
        Map<String, Object> params = Map.of("accountId", accountId);
        return jdbcHelper.queryPaged(
                baseSql, countSql, params, pageRequest,
                AccountRowMappers.LEDGER_MAPPER, LEDGER_SORT_COLUMNS, "created_at"
        );
    }
}
