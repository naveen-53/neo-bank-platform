package com.neo.account.web;

import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.dto.AccountResponse;
import com.neo.account.dto.BalanceAdjustRequest;
import com.neo.account.dto.CreateAccountRequest;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    public ResponseEntity<ApiResponse<AccountResponse>> create(@Valid @RequestBody CreateAccountRequest request) {
        AccountResponse created = accountService.createAccount(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Account created", created));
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
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) AccountType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir) {
        PageRequest pageRequest = new PageRequest(page, size, sortBy, sortDir);
        return ResponseEntity.ok(ApiResponse.ok(accountService.listAccounts(userId, status, type, pageRequest)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AccountResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAccountRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Account updated", accountService.updateAccount(id, request)));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<ApiResponse<AccountResponse>> close(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Account closed", accountService.closeAccount(id)));
    }

    @PostMapping("/{id}/balance-adjust")
    public ResponseEntity<ApiResponse<AccountResponse>> adjustBalance(
            @PathVariable Long id,
            @Valid @RequestBody BalanceAdjustRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Balance adjusted", accountService.adjustBalance(id, request)));
    }
}
