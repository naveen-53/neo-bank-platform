package com.neo.account.dto;

import com.neo.account.domain.AccountType;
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
public class CreateAccountRequest {

    @NotNull(message = "userId is required")
    private Long userId;

    @NotNull(message = "accountType is required")
    private AccountType accountType;

    @DecimalMin(value = "0.00", message = "initialBalance cannot be negative")
    private BigDecimal initialBalance;

    @Size(min = 3, max = 3, message = "currency must be a 3-letter code")
    private String currency;
}
