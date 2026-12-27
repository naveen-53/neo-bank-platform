package com.neo.transfer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request payload sent to neo-account-service POST /api/v1/accounts/transfer.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExternalTransferPayload {

    private Long fromAccountId;
    private Long toAccountId;
    private BigDecimal amount;
    private String description;
}
