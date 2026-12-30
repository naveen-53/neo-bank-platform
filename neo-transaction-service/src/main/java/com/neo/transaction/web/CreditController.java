package com.neo.transaction.web;

import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.common.dto.ApiResponse;
import com.neo.transaction.domain.TransactionStatus;
import com.neo.transaction.domain.TransactionType;
import com.neo.transaction.dto.CreateTransactionRequest;
import com.neo.transaction.dto.TransactionResponse;
import com.neo.transaction.dto.UpdateTransactionDetailsRequest;
import com.neo.transaction.service.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/credits")
@RequiredArgsConstructor
public class CreditController {

    private final TransactionService transactionService;

    @PostMapping
    public ResponseEntity<ApiResponse<TransactionResponse>> credit(@Valid @RequestBody CreateTransactionRequest request) {
        TransactionResponse created = transactionService.credit(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Credit completed", created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TransactionResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(transactionService.getByIdAndType(id, TransactionType.CREDIT)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResult<TransactionResponse>>> list(
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        PageRequest pageRequest = new PageRequest(page, size, sortBy, sortDir);
        return ResponseEntity.ok(ApiResponse.ok(
                transactionService.listByType(TransactionType.CREDIT, accountId, status, pageRequest)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<TransactionResponse>> updateDetails(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTransactionDetailsRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Credit details updated",
                transactionService.updateDetails(id, TransactionType.CREDIT, request)));
    }

    @PostMapping("/{id}/reverse")
    public ResponseEntity<ApiResponse<TransactionResponse>> reverse(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Credit transaction reversed",
                transactionService.reverse(id, TransactionType.CREDIT)));
    }
}
