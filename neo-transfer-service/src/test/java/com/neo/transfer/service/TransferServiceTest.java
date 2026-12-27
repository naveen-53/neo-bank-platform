package com.neo.transfer.service;

import com.neo.common.error.BadRequestException;
import com.neo.common.error.InsufficientFundsException;
import com.neo.transfer.client.AccountClient;
import com.neo.transfer.domain.Transfer;
import com.neo.transfer.domain.TransferStatus;
import com.neo.transfer.dto.AccountDto;
import com.neo.transfer.dto.CreateTransferRequest;
import com.neo.transfer.dto.TransferResponse;
import com.neo.transfer.repository.TransferRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private AccountClient accountClient;

    @InjectMocks
    private TransferService transferService;

    @Test
    void rejectsSelfTransfer() {
        CreateTransferRequest req = CreateTransferRequest.builder()
                .fromAccountId(1L)
                .toAccountId(1L)
                .amount(new BigDecimal("100.00"))
                .build();

        assertThatThrownBy(() -> transferService.createTransfer(req))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void completesTransferWhenAccountServiceSucceeds() {
        when(accountClient.getAccount(1L)).thenReturn(AccountDto.builder().id(1L).currency("INR").status("ACTIVE").build());
        when(accountClient.getAccount(2L)).thenReturn(AccountDto.builder().id(2L).currency("INR").status("ACTIVE").build());
        when(transferRepository.insert(any(Transfer.class))).thenReturn(10L);
        when(transferRepository.findById(10L)).thenReturn(Optional.of(Transfer.builder()
                .id(10L)
                .fromAccountId(1L)
                .toAccountId(2L)
                .amount(new BigDecimal("500.0000"))
                .currency("INR")
                .description("Gift")
                .status(TransferStatus.COMPLETED)
                .build()));

        TransferResponse response = transferService.createTransfer(CreateTransferRequest.builder()
                .fromAccountId(1L)
                .toAccountId(2L)
                .amount(new BigDecimal("500.00"))
                .description("Gift")
                .build());

        assertThat(response.getStatus()).isEqualTo(TransferStatus.COMPLETED);
        verify(transferRepository).updateStatus(eq(10L), eq(TransferStatus.COMPLETED), eq(null));
    }

    @Test
    void marksTransferFailedWhenAccountServiceRejects() {
        when(accountClient.getAccount(1L)).thenReturn(AccountDto.builder().id(1L).currency("INR").status("ACTIVE").build());
        when(accountClient.getAccount(2L)).thenReturn(AccountDto.builder().id(2L).currency("INR").status("ACTIVE").build());
        when(transferRepository.insert(any(Transfer.class))).thenReturn(11L);
        doThrow(new InsufficientFundsException("Insufficient funds")).when(accountClient).executeTransfer(any());

        assertThatThrownBy(() -> transferService.createTransfer(CreateTransferRequest.builder()
                .fromAccountId(1L)
                .toAccountId(2L)
                .amount(new BigDecimal("9999.00"))
                .build()))
                .isInstanceOf(InsufficientFundsException.class);

        verify(transferRepository).updateStatus(eq(11L), eq(TransferStatus.FAILED), eq("Insufficient funds"));
    }
}
