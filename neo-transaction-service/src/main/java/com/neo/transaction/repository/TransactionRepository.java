package com.neo.transaction.repository;

import com.neo.common.db.JdbcHelper;
import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.transaction.domain.Transaction;
import com.neo.transaction.domain.TransactionStatus;
import com.neo.transaction.domain.TransactionType;
import com.neo.transaction.dto.TransactionRowMappers;
import com.neo.transaction.dto.TransactionSearchCriteria;
import com.neo.transaction.dto.TransactionSummaryItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class TransactionRepository {

    private static final Set<String> SORT_COLUMNS = Set.of(
            "id", "account_id", "transaction_type", "amount", "status", "reference_number", "created_at", "updated_at"
    );

    private static final String BASE_COLUMNS = """
            id, account_id, transaction_type, amount, currency, balance_before, balance_after,
            reference_number, description, status, failure_reason,
            original_transaction_id, reversed_by_id, reversed_at, created_at, updated_at
            """;

    private final JdbcHelper jdbcHelper;

    public Long insert(Transaction tx) {
        String sql = """
                INSERT INTO transactions (
                    account_id, transaction_type, amount, currency, balance_before, balance_after,
                    reference_number, description, status, failure_reason, original_transaction_id
                )
                VALUES (
                    :accountId, :transactionType, :amount, :currency, :balanceBefore, :balanceAfter,
                    :referenceNumber, :description, :status, :failureReason, :originalTransactionId
                )
                """;
        Map<String, Object> params = new HashMap<>();
        params.put("accountId", tx.getAccountId());
        params.put("transactionType", tx.getTransactionType().name());
        params.put("amount", tx.getAmount());
        params.put("currency", tx.getCurrency());
        params.put("balanceBefore", tx.getBalanceBefore());
        params.put("balanceAfter", tx.getBalanceAfter());
        params.put("referenceNumber", tx.getReferenceNumber());
        params.put("description", tx.getDescription());
        params.put("status", tx.getStatus().name());
        params.put("failureReason", tx.getFailureReason());
        params.put("originalTransactionId", tx.getOriginalTransactionId());
        return jdbcHelper.insertAndReturnKey(sql, params, "id");
    }

    public Optional<Transaction> findById(Long id) {
        String sql = "SELECT " + BASE_COLUMNS + " FROM transactions WHERE id = ?";
        return jdbcHelper.queryOptional(sql, TransactionRowMappers.TRANSACTION_ROW_MAPPER, id);
    }

    public Optional<Transaction> findByIdAndType(Long id, TransactionType type) {
        String sql = "SELECT " + BASE_COLUMNS + " FROM transactions WHERE id = ? AND transaction_type = ?";
        return jdbcHelper.queryOptional(sql, TransactionRowMappers.TRANSACTION_ROW_MAPPER, id, type.name());
    }

    public PageResult<Transaction> search(TransactionSearchCriteria criteria, PageRequest pageRequest) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        Map<String, Object> params = new HashMap<>();

        if (criteria.getAccountId() != null) {
            where.append(" AND account_id = :accountId");
            params.put("accountId", criteria.getAccountId());
        }
        if (criteria.getType() != null) {
            where.append(" AND transaction_type = :type");
            params.put("type", criteria.getType().name());
        }
        if (criteria.getStatus() != null) {
            where.append(" AND status = :status");
            params.put("status", criteria.getStatus().name());
        }
        if (criteria.getReferenceNumber() != null && !criteria.getReferenceNumber().isBlank()) {
            where.append(" AND LOWER(reference_number) LIKE :ref");
            params.put("ref", "%" + criteria.getReferenceNumber().trim().toLowerCase() + "%");
        }
        if (criteria.getKeyword() != null && !criteria.getKeyword().isBlank()) {
            where.append(" AND (LOWER(description) LIKE :kw OR LOWER(reference_number) LIKE :kw)");
            params.put("kw", "%" + criteria.getKeyword().trim().toLowerCase() + "%");
        }
        if (criteria.getMinAmount() != null) {
            where.append(" AND amount >= :minAmount");
            params.put("minAmount", criteria.getMinAmount());
        }
        if (criteria.getMaxAmount() != null) {
            where.append(" AND amount <= :maxAmount");
            params.put("maxAmount", criteria.getMaxAmount());
        }
        if (criteria.getFromDate() != null) {
            where.append(" AND created_at >= :fromDate");
            params.put("fromDate", Timestamp.from(criteria.getFromDate()));
        }
        if (criteria.getToDate() != null) {
            where.append(" AND created_at <= :toDate");
            params.put("toDate", Timestamp.from(criteria.getToDate()));
        }

        String dataSql = "SELECT " + BASE_COLUMNS + " FROM transactions" + where;
        String countSql = "SELECT COUNT(*) FROM transactions" + where;

        return jdbcHelper.queryPaged(
                dataSql, countSql, params, pageRequest,
                TransactionRowMappers.TRANSACTION_ROW_MAPPER, SORT_COLUMNS, "created_at"
        );
    }

    public int updateDetails(Long id, String description, String referenceNumber) {
        String sql = """
                UPDATE transactions
                SET description = :description,
                    reference_number = :referenceNumber,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("description", description);
        params.put("referenceNumber", referenceNumber);
        return jdbcHelper.updateNamed(sql, params);
    }

    public int markReversed(Long originalId, Long reversalId) {
        String sql = """
                UPDATE transactions
                SET status = :status,
                    reversed_by_id = :reversedById,
                    reversed_at = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :originalId
                """;
        Map<String, Object> params = new HashMap<>();
        params.put("status", TransactionStatus.REVERSED.name());
        params.put("reversedById", reversalId);
        params.put("originalId", originalId);
        return jdbcHelper.updateNamed(sql, params);
    }

    public List<TransactionSummaryItem> getSummary() {
        String sql = """
                SELECT transaction_type,
                       status,
                       COUNT(*) AS tx_count,
                       COALESCE(SUM(amount), 0) AS total_amount
                FROM transactions
                GROUP BY transaction_type, status
                ORDER BY transaction_type ASC, status ASC
                """;
        return jdbcHelper.queryList(sql, TransactionRowMappers.SUMMARY_ROW_MAPPER);
    }
}
