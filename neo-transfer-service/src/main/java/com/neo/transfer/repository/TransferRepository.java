package com.neo.transfer.repository;

import com.neo.common.db.JdbcHelper;
import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.transfer.domain.Transfer;
import com.neo.transfer.domain.TransferStatus;
import com.neo.transfer.dto.TransferRowMappers;
import com.neo.transfer.dto.TransferSummaryItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Data access layer for transfers built on reusable JdbcHelper methods.
 */
@Repository
@RequiredArgsConstructor
public class TransferRepository {

    private static final Set<String> SORT_COLUMNS = Set.of(
            "id", "from_account_id", "to_account_id", "amount", "status", "created_at"
    );

    private final JdbcHelper jdbcHelper;

    public Long insert(Transfer transfer) {
        String sql = """
                INSERT INTO transfers (from_account_id, to_account_id, amount, currency, description, status)
                VALUES (:fromAccountId, :toAccountId, :amount, :currency, :description, :status)
                """;
        Map<String, Object> params = Map.of(
                "fromAccountId", transfer.getFromAccountId(),
                "toAccountId", transfer.getToAccountId(),
                "amount", transfer.getAmount(),
                "currency", transfer.getCurrency(),
                "description", transfer.getDescription(),
                "status", transfer.getStatus().name()
        );
        return jdbcHelper.insertAndReturnKey(sql, params, "id");
    }

    public Optional<Transfer> findById(Long id) {
        return jdbcHelper.queryOptional("SELECT * FROM transfers WHERE id = ?", TransferRowMappers.TRANSFER_MAPPER, id);
    }

    public void updateStatus(Long id, TransferStatus status, String failureReason) {
        String sql = """
                UPDATE transfers
                SET status = ?, failure_reason = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        jdbcHelper.updateExpectingOne(sql, "Transfer not found with id: " + id, status.name(), failureReason, id);
    }

    public PageResult<Transfer> findPaged(TransferStatus status, Long fromAccountId, PageRequest pageRequest) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        Map<String, Object> params = new HashMap<>();

        if (status != null) {
            where.append(" AND status = :status");
            params.put("status", status.name());
        }
        if (fromAccountId != null) {
            where.append(" AND from_account_id = :fromAccountId");
            params.put("fromAccountId", fromAccountId);
        }

        String baseSql = "SELECT * FROM transfers" + where;
        String countSql = "SELECT COUNT(*) FROM transfers" + where;
        return jdbcHelper.queryPaged(
                baseSql, countSql, params, pageRequest,
                TransferRowMappers.TRANSFER_MAPPER, SORT_COLUMNS, "created_at"
        );
    }

    /**
     * Example SQL aggregate query returning count and sum grouped by transfer status.
     */
    public List<TransferSummaryItem> getSummary() {
        String sql = """
                SELECT status,
                       COUNT(*) AS transfer_count,
                       COALESCE(SUM(amount), 0) AS total_amount
                FROM transfers
                GROUP BY status
                ORDER BY status ASC
                """;
        return jdbcHelper.queryList(sql, TransferRowMappers.SUMMARY_MAPPER);
    }
}
