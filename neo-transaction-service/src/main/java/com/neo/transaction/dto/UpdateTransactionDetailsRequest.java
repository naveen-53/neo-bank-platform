package com.neo.transaction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTransactionDetailsRequest {

    @NotBlank(message = "description is required")
    @Size(max = 255, message = "description must be at most 255 characters")
    private String description;

    @Size(max = 64, message = "referenceNumber must be at most 64 characters")
    private String referenceNumber;
}
