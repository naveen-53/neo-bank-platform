package com.neo.account.service;

import com.neo.account.domain.Account;
import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import com.neo.account.dto.BalanceAdjustRequest;
import com.neo.account.repository.AccountRepository;
import com.neo.account.repository.UserRepository;
import com.neo.common.error.BadRequestException;
import com.neo.common.error.InsufficientFundsException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    void adjustBalance_debitInsufficientFunds_throws422() {
        Account account = Account.builder()
                .id(1L)
                .status(AccountStatus.ACTIVE)
                .balance(new BigDecimal("500.0000"))
                .build();
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountService.adjustBalance(1L,
                new BalanceAdjustRequest("DEBIT", new BigDecimal("1000.00"))))
                .isInstanceOf(InsufficientFundsException.class);
    }

    @Test
    void adjustBalance_frozenAccount_throwsBadRequest() {
        Account account = Account.builder()
                .id(4L)
                .status(AccountStatus.FROZEN)
                .balance(new BigDecimal("2000.0000"))
                .build();
        when(accountRepository.findById(4L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountService.adjustBalance(4L,
                new BalanceAdjustRequest("CREDIT", new BigDecimal("100.00"))))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void adjustBalance_creditUpdatesBalance() {
        Account before = Account.builder()
                .id(1L)
                .accountType(AccountType.SAVINGS)
                .status(AccountStatus.ACTIVE)
                .balance(new BigDecimal("1000.0000"))
                .currency("INR")
                .build();
        Account after = Account.builder()
                .id(1L)
                .accountType(AccountType.SAVINGS)
                .status(AccountStatus.ACTIVE)
                .balance(new BigDecimal("1500.0000"))
                .currency("INR")
                .build();
        when(accountRepository.findById(1L)).thenReturn(Optional.of(before), Optional.of(after));

        var result = accountService.adjustBalance(1L,
                new BalanceAdjustRequest("CREDIT", new BigDecimal("500.00")));

        verify(accountRepository).updateBalance(1L, new BigDecimal("1500.0000"));
        assertThat(result.getBalance()).isEqualByComparingTo("1500.0000");
    }

    @Test
    void closeAccount_marksClosed() {
        Account active = Account.builder()
                .id(2L)
                .accountType(AccountType.CHECKING)
                .status(AccountStatus.ACTIVE)
                .currency("INR")
                .build();
        Account closed = Account.builder()
                .id(2L)
                .accountType(AccountType.CHECKING)
                .status(AccountStatus.CLOSED)
                .currency("INR")
                .build();
        when(accountRepository.findById(2L)).thenReturn(Optional.of(active), Optional.of(closed));

        var result = accountService.closeAccount(2L);

        verify(accountRepository).update(2L, AccountType.CHECKING, AccountStatus.CLOSED, "INR");
        assertThat(result.getStatus()).isEqualTo(AccountStatus.CLOSED);
    }
}
