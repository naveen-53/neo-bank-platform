package com.neo.transaction.web;

import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.common.dto.ApiResponse;
import com.neo.transaction.domain.TransactionStatus;
import com.neo.transaction.domain.TransactionType;
import com.neo.transaction.dto.TransactionResponse;
import com.neo.transaction.dto.TransactionSearchCriteria;
import com.neo.transaction.dto.TransactionSummaryItem;
import com.neo.transaction.service.TransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResult<TransactionResponse>>> listAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        PageRequest pageRequest = new PageRequest(page, size, sortBy, sortDir);
        return ResponseEntity.ok(ApiResponse.ok(
                transactionService.search(TransactionSearchCriteria.builder().build(), pageRequest)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TransactionResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(transactionService.getById(id)));
    }

    @GetMapping("/history/{accountId}")
    public ResponseEntity<ApiResponse<PageResult<TransactionResponse>>> history(
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        PageRequest pageRequest = new PageRequest(page, size, sortBy, sortDir);
        return ResponseEntity.ok(ApiResponse.ok(transactionService.getHistoryByAccount(accountId, pageRequest)));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<PageResult<TransactionResponse>>> search(
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) String referenceNumber,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        TransactionSearchCriteria criteria = TransactionSearchCriteria.builder()
                .accountId(accountId)
                .type(type)
                .status(status)
                .referenceNumber(referenceNumber)
                .keyword(keyword)
                .minAmount(minAmount)
                .maxAmount(maxAmount)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();
        PageRequest pageRequest = new PageRequest(page, size, sortBy, sortDir);
        return ResponseEntity.ok(ApiResponse.ok(transactionService.search(criteria, pageRequest)));
    }

    @PostMapping("/{id}/reverse")
    public ResponseEntity<ApiResponse<TransactionResponse>> reverse(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Transaction reversed",
                transactionService.reverse(id, null)));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<List<TransactionSummaryItem>>> summary() {
        return ResponseEntity.ok(ApiResponse.ok(transactionService.getSummary()));
    }
}
