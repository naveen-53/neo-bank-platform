package com.neo.transaction.service;

import com.neo.common.error.BadRequestException;
import com.neo.common.error.BankException;
import com.neo.transaction.client.AccountClient;
import com.neo.transaction.domain.Transaction;
import com.neo.transaction.domain.TransactionStatus;
import com.neo.transaction.domain.TransactionType;
import com.neo.transaction.dto.AccountDto;
import com.neo.transaction.dto.CreateTransactionRequest;
import com.neo.transaction.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountClient accountClient;

    @InjectMocks
    private TransactionService transactionService;

    @Test
    void debit_completedRecordsTransactionWithBalances() {
        when(accountClient.getAccount(1L)).thenReturn(AccountDto.builder()
                .id(1L).balance(new BigDecimal("5000.0000")).currency("INR").status("ACTIVE").build());
        when(accountClient.adjustBalance(1L, "DEBIT", new BigDecimal("500.0000")))
                .thenReturn(AccountDto.builder().id(1L).balance(new BigDecimal("4500.0000")).currency("INR").build());
        when(transactionRepository.insert(any(Transaction.class))).thenReturn(10L);
        when(transactionRepository.findById(10L)).thenReturn(Optional.of(Transaction.builder()
                .id(10L)
                .accountId(1L)
                .transactionType(TransactionType.DEBIT)
                .amount(new BigDecimal("500.0000"))
                .balanceBefore(new BigDecimal("5000.0000"))
                .balanceAfter(new BigDecimal("4500.0000"))
                .status(TransactionStatus.COMPLETED)
                .build()));

        var res = transactionService.debit(CreateTransactionRequest.builder()
                .accountId(1L)
                .amount(new BigDecimal("500.00"))
                .description("ATM")
                .build());

        assertThat(res.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(res.getBalanceAfter()).isEqualByComparingTo("4500.0000");
    }

    @Test
    void debit_insufficientFundsRecordsFailedAndRethrows() {
        when(accountClient.getAccount(1L)).thenReturn(AccountDto.builder()
                .id(1L).balance(new BigDecimal("100.0000")).currency("INR").status("ACTIVE").build());
        when(accountClient.adjustBalance(eq(1L), eq("DEBIT"), any(BigDecimal.class)))
                .thenThrow(new BankException(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient funds"));

        assertThatThrownBy(() -> transactionService.debit(CreateTransactionRequest.builder()
                .accountId(1L).amount(new BigDecimal("500.00")).build()))
                .isInstanceOf(BankException.class)
                .hasMessageContaining("Insufficient funds");

        verify(transactionRepository).insert(any(Transaction.class));
    }

    @Test
    void reverse_alreadyReversedThrowsBadRequest() {
        when(transactionRepository.findById(5L)).thenReturn(Optional.of(Transaction.builder()
                .id(5L)
                .status(TransactionStatus.REVERSED)
                .transactionType(TransactionType.DEBIT)
                .build()));

        assertThatThrownBy(() -> transactionService.reverse(5L, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only COMPLETED");
    }

    @Test
    void reverse_debitCreatesCompensatingCreditAndMarksOriginalReversed() {
        Transaction original = Transaction.builder()
                .id(7L)
                .accountId(1L)
                .transactionType(TransactionType.DEBIT)
                .amount(new BigDecimal("250.0000"))
                .currency("INR")
                .status(TransactionStatus.COMPLETED)
                .build();
        when(transactionRepository.findByIdAndType(7L, TransactionType.DEBIT)).thenReturn(Optional.of(original));
        when(accountClient.getAccount(1L)).thenReturn(AccountDto.builder()
                .id(1L).balance(new BigDecimal("1000.0000")).currency("INR").build());
        when(accountClient.adjustBalance(1L, "CREDIT", new BigDecimal("250.0000")))
                .thenReturn(AccountDto.builder().id(1L).balance(new BigDecimal("1250.0000")).currency("INR").build());
        when(transactionRepository.insert(any(Transaction.class))).thenReturn(8L);
        when(transactionRepository.findById(8L)).thenReturn(Optional.of(Transaction.builder()
                .id(8L)
                .accountId(1L)
                .transactionType(TransactionType.CREDIT)
                .amount(new BigDecimal("250.0000"))
                .status(TransactionStatus.COMPLETED)
                .originalTransactionId(7L)
                .build()));

        var res = transactionService.reverse(7L, TransactionType.DEBIT);

        verify(transactionRepository).markReversed(7L, 8L);
        assertThat(res.getTransactionType()).isEqualTo(TransactionType.CREDIT);
        assertThat(res.getOriginalTransactionId()).isEqualTo(7L);
    }
}
