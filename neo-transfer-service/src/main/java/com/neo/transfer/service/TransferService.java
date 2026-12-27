package com.neo.transfer.service;

import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.common.error.BadRequestException;
import com.neo.common.error.BankException;
import com.neo.common.error.ResourceNotFoundException;
import com.neo.transfer.client.AccountClient;
import com.neo.transfer.domain.Transfer;
import com.neo.transfer.domain.TransferStatus;
import com.neo.transfer.dto.AccountDto;
import com.neo.transfer.dto.CreateTransferRequest;
import com.neo.transfer.dto.ExternalTransferPayload;
import com.neo.transfer.dto.TransferResponse;
import com.neo.transfer.dto.TransferSummaryItem;
import com.neo.transfer.repository.TransferRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferService {

    private final TransferRepository transferRepository;
    private final AccountClient accountClient;

    /**
     * Synchronous transfer flow:
     * 1. Validate request inputs.
     * 2. Fetch both accounts from neo-account-service via RestTemplate.
     * 3. Save transfer record as PENDING in transaction_db.
     * 4. Call neo-account-service to atomically move funds.
     * 5. Mark transfer COMPLETED (or FAILED with failure reason on error).
     */
    public TransferResponse createTransfer(CreateTransferRequest request) {
        if (request.getFromAccountId().equals(request.getToAccountId())) {
            throw new BadRequestException("Source and destination accounts must be different");
        }

        AccountDto source = accountClient.getAccount(request.getFromAccountId());
        AccountDto destination = accountClient.getAccount(request.getToAccountId());

        BigDecimal amount = request.getAmount().setScale(4, RoundingMode.HALF_UP);
        String currency = (request.getCurrency() == null || request.getCurrency().isBlank())
                ? source.getCurrency()
                : request.getCurrency().toUpperCase();
        String description = (request.getDescription() == null || request.getDescription().isBlank())
                ? "Fund transfer"
                : request.getDescription().trim();

        Transfer transfer = Transfer.builder()
                .fromAccountId(source.getId())
                .toAccountId(destination.getId())
                .amount(amount)
                .currency(currency)
                .description(description)
                .status(TransferStatus.PENDING)
                .build();

        Long transferId = transferRepository.insert(transfer);

        try {
            accountClient.executeTransfer(ExternalTransferPayload.builder()
                    .fromAccountId(source.getId())
                    .toAccountId(destination.getId())
                    .amount(amount)
                    .description(description)
                    .build());

            transferRepository.updateStatus(transferId, TransferStatus.COMPLETED, null);
            log.info("Transfer id={} completed ({} -> {}, amount={})",
                    transferId, source.getId(), destination.getId(), amount);
        } catch (BankException ex) {
            transferRepository.updateStatus(transferId, TransferStatus.FAILED, truncate(ex.getMessage()));
            log.warn("Transfer id={} failed: {}", transferId, ex.getMessage());
            throw ex;
        }

        return TransferResponse.from(requireTransfer(transferId));
    }

    public TransferResponse getById(Long id) {
        return TransferResponse.from(requireTransfer(id));
    }

    public PageResult<TransferResponse> list(TransferStatus status, Long fromAccountId, PageRequest pageRequest) {
        PageResult<Transfer> page = transferRepository.findPaged(status, fromAccountId, pageRequest);
        List<TransferResponse> responses = page.content().stream()
                .map(TransferResponse::from)
                .toList();
        return PageResult.of(responses, page.page(), page.size(), page.totalElements());
    }

    public List<TransferSummaryItem> getSummary() {
        return transferRepository.getSummary();
    }

    private Transfer requireTransfer(Long id) {
        return transferRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found with id: " + id));
    }

    private String truncate(String message) {
        if (message == null) {
            return null;
        }
        return message.length() <= 250 ? message : message.substring(0, 250);
    }
}
