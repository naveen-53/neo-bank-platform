package com.neo.account.service;

import com.neo.account.domain.Account;
import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.domain.LedgerEntry;
import com.neo.account.dto.AccountResponse;
import com.neo.account.dto.AmountRequest;
import com.neo.account.dto.CreateAccountRequest;
import com.neo.account.dto.InternalTransferRequest;
import com.neo.account.dto.LedgerEntryResponse;
import com.neo.account.dto.UpdateAccountRequest;
import com.neo.account.repository.AccountRepository;
import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.common.error.BadRequestException;
import com.neo.common.error.InsufficientFundsException;
import com.neo.common.error.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;

    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request) {
        BigDecimal openingBalance = normalizeAmount(
                request.getInitialBalance() == null ? BigDecimal.ZERO : request.getInitialBalance()
        );
        String currency = (request.getCurrency() == null || request.getCurrency().isBlank())
                ? "INR"
                : request.getCurrency().toUpperCase();

        Account account = Account.builder()
                .accountNumber(generateAccountNumber())
                .holderName(request.getHolderName().trim())
                .email(request.getEmail().trim().toLowerCase())
                .accountType(request.getAccountType())
                .status(AccountStatus.ACTIVE)
                .balance(openingBalance)
                .currency(currency)
                .build();

        Long id = accountRepository.insert(account);
        if (openingBalance.compareTo(BigDecimal.ZERO) > 0) {
            recordLedger(id, "CREDIT", openingBalance, openingBalance, "Opening deposit");
        }

        log.info("Created account id={} number={}", id, account.getAccountNumber());
        return AccountResponse.from(requireAccount(id));
    }

    @Transactional
    public int createAccountsBatch(List<CreateAccountRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new BadRequestException("Batch account list cannot be empty");
        }

        List<Account> accounts = requests.stream()
                .map(req -> Account.builder()
                        .accountNumber(generateAccountNumber())
                        .holderName(req.getHolderName().trim())
                        .email(req.getEmail().trim().toLowerCase())
                        .accountType(req.getAccountType())
                        .status(AccountStatus.ACTIVE)
                        .balance(normalizeAmount(req.getInitialBalance() == null ? BigDecimal.ZERO : req.getInitialBalance()))
                        .currency((req.getCurrency() == null || req.getCurrency().isBlank()) ? "INR" : req.getCurrency().toUpperCase())
                        .build())
                .toList();

        int[] results = accountRepository.batchInsert(accounts);
        log.info("Batch inserted {} accounts", results.length);
        return results.length;
    }

    public AccountResponse getAccountById(Long id) {
        return AccountResponse.from(requireAccount(id));
    }

    public AccountResponse getAccountByNumber(String accountNumber) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with number: " + accountNumber));
        return AccountResponse.from(account);
    }

    public PageResult<AccountResponse> listAccounts(AccountStatus status, AccountType type, PageRequest pageRequest) {
        PageResult<Account> page = accountRepository.findAllPaged(status, type, pageRequest);
        List<AccountResponse> responses = page.content().stream()
                .map(AccountResponse::from)
                .toList();
        return PageResult.of(responses, page.page(), page.size(), page.totalElements());
    }

    @Transactional
    public AccountResponse updateAccount(Long id, UpdateAccountRequest request) {
        requireAccount(id);
        accountRepository.updateDetails(id, request.getHolderName().trim(), request.getEmail().trim().toLowerCase());
        return AccountResponse.from(requireAccount(id));
    }

    @Transactional
    public AccountResponse updateStatus(Long id, AccountStatus newStatus) {
        requireAccount(id);
        accountRepository.updateStatus(id, newStatus);
        log.info("Updated account id={} status={}", id, newStatus);
        return AccountResponse.from(requireAccount(id));
    }

    @Transactional
    public AccountResponse deposit(Long id, AmountRequest request) {
        Account account = requireActiveAccount(id);
        BigDecimal amount = normalizeAmount(request.getAmount());
        BigDecimal newBalance = account.getBalance().add(amount);

        accountRepository.updateBalance(id, newBalance);
        String desc = resolveDescription(request.getDescription(), "Cash deposit");
        recordLedger(id, "CREDIT", amount, newBalance, desc);

        log.info("Deposited {} into account id={}", amount, id);
        return AccountResponse.from(requireAccount(id));
    }

    @Transactional
    public AccountResponse withdraw(Long id, AmountRequest request) {
        Account account = requireActiveAccount(id);
        BigDecimal amount = normalizeAmount(request.getAmount());
        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds in account id: " + id);
        }

        BigDecimal newBalance = account.getBalance().subtract(amount);
        accountRepository.updateBalance(id, newBalance);
        String desc = resolveDescription(request.getDescription(), "Cash withdrawal");
        recordLedger(id, "DEBIT", amount, newBalance, desc);

        log.info("Withdrew {} from account id={}", amount, id);
        return AccountResponse.from(requireAccount(id));
    }

    /**
     * Atomically debits one account and credits another within a single DB transaction.
     * Called synchronously by neo-transfer-service via RestTemplate.
     */
    @Transactional
    public void transferBetweenAccounts(InternalTransferRequest request) {
        if (request.getFromAccountId().equals(request.getToAccountId())) {
            throw new BadRequestException("Source and destination accounts must be different");
        }

        Account source = requireActiveAccount(request.getFromAccountId());
        Account destination = requireActiveAccount(request.getToAccountId());
        BigDecimal amount = normalizeAmount(request.getAmount());

        if (source.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds in source account id: " + source.getId());
        }

        BigDecimal newSourceBalance = source.getBalance().subtract(amount);
        BigDecimal newDestBalance = destination.getBalance().add(amount);

        accountRepository.updateBalance(source.getId(), newSourceBalance);
        accountRepository.updateBalance(destination.getId(), newDestBalance);

        String desc = resolveDescription(request.getDescription(), "Account transfer");
        recordLedger(source.getId(), "DEBIT", amount, newSourceBalance, desc + " -> " + destination.getAccountNumber());
        recordLedger(destination.getId(), "CREDIT", amount, newDestBalance, desc + " <- " + source.getAccountNumber());

        log.info("Transferred {} from account {} to account {}", amount, source.getId(), destination.getId());
    }

    public PageResult<LedgerEntryResponse> getLedger(Long accountId, PageRequest pageRequest) {
        if (!accountRepository.existsById(accountId)) {
            throw new ResourceNotFoundException("Account not found with id: " + accountId);
        }
        PageResult<LedgerEntry> page = accountRepository.findLedgerByAccountPaged(accountId, pageRequest);
        List<LedgerEntryResponse> responses = page.content().stream()
                .map(LedgerEntryResponse::from)
                .toList();
        return PageResult.of(responses, page.page(), page.size(), page.totalElements());
    }

    private Account requireAccount(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id));
    }

    private Account requireActiveAccount(Long id) {
        Account account = requireAccount(id);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BadRequestException("Account id " + id + " is not ACTIVE (current status: " + account.getStatus() + ")");
        }
        return account;
    }

    private void recordLedger(Long accountId, String entryType, BigDecimal amount, BigDecimal balanceAfter, String description) {
        LedgerEntry entry = LedgerEntry.builder()
                .accountId(accountId)
                .entryType(entryType)
                .amount(amount)
                .balanceAfter(balanceAfter)
                .description(description)
                .build();
        accountRepository.insertLedgerEntry(entry);
    }

    private String resolveDescription(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    private BigDecimal normalizeAmount(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    private String generateAccountNumber() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "NEO-" + suffix;
    }
}
