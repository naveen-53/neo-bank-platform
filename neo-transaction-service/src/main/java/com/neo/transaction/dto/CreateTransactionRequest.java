package com.neo.transaction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTransactionRequest {

    @NotNull(message = "accountId is required")
    private Long accountId;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than zero")
    private BigDecimal amount;

    @Size(min = 3, max = 3, message = "currency must be a 3-letter code")
    private String currency;

    @Size(max = 64, message = "referenceNumber must be at most 64 characters")
    private String referenceNumber;

    @Size(max = 255, message = "description must be at most 255 characters")
    private String description;
}
