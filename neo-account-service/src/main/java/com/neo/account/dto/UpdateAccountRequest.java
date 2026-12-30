package com.neo.account.dto;

import com.neo.account.domain.AccountStatus;
import com.neo.account.domain.AccountType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateAccountRequest {

    @NotNull(message = "accountType is required")
    private AccountType accountType;

    @NotNull(message = "status is required")
    private AccountStatus status;

    @Size(min = 3, max = 3, message = "currency must be a 3-letter code")
    private String currency;
}
