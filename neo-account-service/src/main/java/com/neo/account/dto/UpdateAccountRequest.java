package com.neo.account.dto;

import jakarta.validation.constraints.Email;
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
public class UpdateAccountRequest {

    @NotBlank(message = "holderName is required")
    @Size(max = 120, message = "holderName must be at most 120 characters")
    private String holderName;

    @NotBlank(message = "email is required")
    @Email(message = "email must be valid")
    private String email;
}
