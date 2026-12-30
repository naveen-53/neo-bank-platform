package com.neo.account.service;

import com.neo.account.domain.Account;
import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.dto.AccountResponse;
import com.neo.account.dto.BalanceAdjustRequest;
import com.neo.account.dto.CreateAccountRequest;
import com.neo.account.dto.UpdateAccountRequest;
import com.neo.account.repository.AccountRepository;
import com.neo.account.repository.UserRepository;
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
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private static final String DEFAULT_CURRENCY = "INR";

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;

    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request) {
        if (!userRepository.existsById(request.getUserId())) {
            throw new ResourceNotFoundException("User not found with id: " + request.getUserId());
        }

        BigDecimal initialBalance = request.getInitialBalance() == null
                ? BigDecimal.ZERO
                : normalize(request.getInitialBalance());
        String currency = normalizeCurrency(request.getCurrency());

        Account account = Account.builder()
                .userId(request.getUserId())
                .accountNumber(generateAccountNumber())
                .accountType(request.getAccountType())
                .status(AccountStatus.ACTIVE)
                .balance(initialBalance)
                .currency(currency)
                .build();

        Long id = accountRepository.insert(account);
        log.info("Created account id={} number={} userId={}", id, account.getAccountNumber(), account.getUserId());
        return AccountResponse.from(requireAccount(id));
    }

    public AccountResponse getAccountById(Long id) {
        return AccountResponse.from(requireAccount(id));
    }

    public AccountResponse getAccountByNumber(String accountNumber) {
        Account account = accountRepository.findByAccountNumber(accountNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with number: " + accountNumber));
        return AccountResponse.from(account);
    }

    public PageResult<AccountResponse> listAccounts(
            Long userId,
            AccountStatus status,
            AccountType type,
            PageRequest pageRequest
    ) {
        PageResult<Account> page = accountRepository.findAllPaged(userId, status, type, pageRequest);
        return new PageResult<>(
                page.content().stream().map(AccountResponse::from).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages()
        );
    }

    @Transactional
    public AccountResponse updateAccount(Long id, UpdateAccountRequest request) {
        Account existing = requireAccount(id);
        String currency = request.getCurrency() == null
                ? existing.getCurrency()
                : normalizeCurrency(request.getCurrency());
        accountRepository.update(id, request.getAccountType(), request.getStatus(), currency);
        log.info("Updated account id={} type={} status={}", id, request.getAccountType(), request.getStatus());
        return AccountResponse.from(requireAccount(id));
    }

    @Transactional
    public AccountResponse closeAccount(Long id) {
        Account existing = requireAccount(id);
        if (existing.getStatus() == AccountStatus.CLOSED) {
            throw new BadRequestException("Account id=" + id + " is already CLOSED");
        }
        accountRepository.update(id, existing.getAccountType(), AccountStatus.CLOSED, existing.getCurrency());
        log.info("Closed account id={}", id);
        return AccountResponse.from(requireAccount(id));
    }

    @Transactional
    public AccountResponse adjustBalance(Long id, BalanceAdjustRequest request) {
        Account account = requireAccount(id);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BadRequestException("Account id=" + id + " is " + account.getStatus() + " and cannot be adjusted");
        }

        BigDecimal amount = normalize(request.getAmount());
        BigDecimal newBalance;

        if ("DEBIT".equalsIgnoreCase(request.getType())) {
            if (account.getBalance().compareTo(amount) < 0) {
                throw new InsufficientFundsException("Insufficient funds in account id: " + id);
            }
            newBalance = normalize(account.getBalance().subtract(amount));
        } else if ("CREDIT".equalsIgnoreCase(request.getType())) {
            newBalance = normalize(account.getBalance().add(amount));
        } else {
            throw new BadRequestException("Unsupported adjustment type: " + request.getType());
        }

        accountRepository.updateBalance(id, newBalance);
        log.info("Adjusted balance for account id={} type={} amount={} newBalance={}",
                id, request.getType(), amount, newBalance);
        return AccountResponse.from(requireAccount(id));
    }

    private Account requireAccount(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id));
    }

    private BigDecimal normalize(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    private String normalizeCurrency(String currency) {
        return (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency.trim().toUpperCase();
    }

    private String generateAccountNumber() {
        return "NEO-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
