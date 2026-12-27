package com.neo.transfer.web;

import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.common.dto.ApiResponse;
import com.neo.transfer.domain.TransferStatus;
import com.neo.transfer.dto.CreateTransferRequest;
import com.neo.transfer.dto.TransferResponse;
import com.neo.transfer.dto.TransferSummaryItem;
import com.neo.transfer.service.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @PostMapping
    public ResponseEntity<ApiResponse<TransferResponse>> create(@Valid @RequestBody CreateTransferRequest request) {
        TransferResponse created = transferService.createTransfer(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Transfer completed", created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TransferResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(transferService.getById(id)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResult<TransferResponse>>> list(
            @RequestParam(required = false) TransferStatus status,
            @RequestParam(required = false) Long fromAccountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        PageRequest pageRequest = new PageRequest(page, size, sortBy, sortDir);
        return ResponseEntity.ok(ApiResponse.ok(transferService.list(status, fromAccountId, pageRequest)));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<List<TransferSummaryItem>>> summary() {
        return ResponseEntity.ok(ApiResponse.ok(transferService.getSummary()));
    }
}
