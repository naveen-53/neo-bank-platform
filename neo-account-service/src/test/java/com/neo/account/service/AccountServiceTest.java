package com.neo.account.service;

import com.neo.account.domain.Account;
import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.dto.AmountRequest;
import com.neo.account.dto.InternalTransferRequest;
import com.neo.account.repository.AccountRepository;
import com.neo.common.error.BadRequestException;
import com.neo.common.error.InsufficientFundsException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    void withdrawThrowsWhenInsufficientFunds() {
        Account account = sampleAccount(1L, AccountStatus.ACTIVE, "100.0000");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountService.withdraw(1L, new AmountRequest(new BigDecimal("250.00"), "ATM")))
                .isInstanceOf(InsufficientFundsException.class);
    }

    @Test
    void depositRejectsFrozenAccount() {
        Account account = sampleAccount(4L, AccountStatus.FROZEN, "1000.0000");
        when(accountRepository.findById(4L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountService.deposit(4L, new AmountRequest(new BigDecimal("50.00"), "Cash")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("FROZEN");
    }

    @Test
    void internalTransferDebitsAndCreditsBothAccounts() {
        Account source = sampleAccount(1L, AccountStatus.ACTIVE, "5000.0000");
        Account target = sampleAccount(2L, AccountStatus.ACTIVE, "1000.0000");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findById(2L)).thenReturn(Optional.of(target));

        accountService.transferBetweenAccounts(InternalTransferRequest.builder()
                .fromAccountId(1L)
                .toAccountId(2L)
                .amount(new BigDecimal("1500.00"))
                .description("Rent")
                .build());

        verify(accountRepository).updateBalance(eq(1L), eq(new BigDecimal("3500.0000")));
        verify(accountRepository).updateBalance(eq(2L), eq(new BigDecimal("2500.0000")));
        verify(accountRepository, times(2)).insertLedgerEntry(any());
    }

    private Account sampleAccount(Long id, AccountStatus status, String balance) {
        return Account.builder()
                .id(id)
                .accountNumber("NEO-10000" + id)
                .holderName("Test User")
                .email("user" + id + "@neobank.example")
                .accountType(AccountType.SAVINGS)
                .status(status)
                .balance(new BigDecimal(balance))
                .currency("INR")
                .build();
    }
}
