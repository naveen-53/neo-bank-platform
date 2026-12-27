package com.neo.account.web;

import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.dto.AccountResponse;
import com.neo.account.dto.AmountRequest;
import com.neo.account.dto.CreateAccountRequest;
import com.neo.account.dto.InternalTransferRequest;
import com.neo.account.dto.LedgerEntryResponse;
import com.neo.account.dto.StatusUpdateRequest;
import com.neo.account.dto.UpdateAccountRequest;
import com.neo.account.service.AccountService;
import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    public ResponseEntity<ApiResponse<AccountResponse>> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        AccountResponse created = accountService.createAccount(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Account created", created));
    }

    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> createBatch(
            @Valid @RequestBody List<@Valid CreateAccountRequest> requests) {
        int count = accountService.createAccountsBatch(requests);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Batch accounts created", Map.of("insertedCount", count)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AccountResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(accountService.getAccountById(id)));
    }

    @GetMapping("/by-number/{accountNumber}")
    public ResponseEntity<ApiResponse<AccountResponse>> getByNumber(@PathVariable String accountNumber) {
        return ResponseEntity.ok(ApiResponse.ok(accountService.getAccountByNumber(accountNumber)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResult<AccountResponse>>> list(
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) AccountType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir) {
        PageRequest pageRequest = new PageRequest(page, size, sortBy, sortDir);
        return ResponseEntity.ok(ApiResponse.ok(accountService.listAccounts(status, type, pageRequest)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AccountResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAccountRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Account updated", accountService.updateAccount(id, request)));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AccountResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Account status updated",
                accountService.updateStatus(id, request.getStatus())));
    }

    @PostMapping("/{id}/deposit")
    public ResponseEntity<ApiResponse<AccountResponse>> deposit(
            @PathVariable Long id,
            @Valid @RequestBody AmountRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Deposit successful", accountService.deposit(id, request)));
    }

    @PostMapping("/{id}/withdraw")
    public ResponseEntity<ApiResponse<AccountResponse>> withdraw(
            @PathVariable Long id,
            @Valid @RequestBody AmountRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Withdrawal successful", accountService.withdraw(id, request)));
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<Void>> transfer(@Valid @RequestBody InternalTransferRequest request) {
        accountService.transferBetweenAccounts(request);
        return ResponseEntity.ok(ApiResponse.ok("Internal transfer completed", null));
    }

    @GetMapping("/{id}/ledger")
    public ResponseEntity<ApiResponse<PageResult<LedgerEntryResponse>>> getLedger(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        PageRequest pageRequest = new PageRequest(page, size, sortBy, sortDir);
        return ResponseEntity.ok(ApiResponse.ok(accountService.getLedger(id, pageRequest)));
    }
}
