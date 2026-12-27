package com.neo.transfer.client;

import com.neo.common.dto.ApiResponse;
import com.neo.common.error.BankException;
import com.neo.common.error.ResourceNotFoundException;
import com.neo.transfer.dto.AccountDto;
import com.neo.transfer.dto.ExternalTransferPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

/**
 * Synchronous HTTP client calling neo-account-service using RestTemplate.
 */
@Slf4j
@Component
public class AccountClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public AccountClient(
            RestTemplate restTemplate,
            @Value("${neo.account-service.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    /**
     * Calls GET /api/v1/accounts/{accountId} on neo-account-service.
     */
    public AccountDto getAccount(Long accountId) {
        String url = baseUrl + "/api/v1/accounts/" + accountId;
        log.debug("RestTemplate GET {}", url);
        try {
            ResponseEntity<ApiResponse<AccountDto>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<>() {}
            );
            ApiResponse<AccountDto> body = response.getBody();
            if (body == null || body.getData() == null) {
                throw new ResourceNotFoundException("Account not found with id: " + accountId);
            }
            return body.getData();
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Account not found with id: " + accountId);
        } catch (HttpStatusCodeException ex) {
            throw translateHttpError(ex);
        } catch (ResourceAccessException ex) {
            throw new BankException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Account service is unreachable: " + ex.getMessage());
        }
    }

    /**
     * Calls POST /api/v1/accounts/transfer on neo-account-service to move funds atomically.
     */
    public void executeTransfer(ExternalTransferPayload payload) {
        String url = baseUrl + "/api/v1/accounts/transfer";
        log.debug("RestTemplate POST {} for {} -> {}", url, payload.getFromAccountId(), payload.getToAccountId());
        try {
            HttpEntity<ExternalTransferPayload> entity = new HttpEntity<>(payload);
            restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    new ParameterizedTypeReference<ApiResponse<Void>>() {}
            );
        } catch (HttpStatusCodeException ex) {
            throw translateHttpError(ex);
        } catch (ResourceAccessException ex) {
            throw new BankException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Account service is unreachable: " + ex.getMessage());
        }
    }

    private BankException translateHttpError(HttpStatusCodeException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.BAD_GATEWAY;
        }
        String message = "Account service error: " + status.getReasonPhrase();
        try {
            ApiResponse<?> errorBody = ex.getResponseBodyAs(ApiResponse.class);
            if (errorBody != null && errorBody.getMessage() != null && !errorBody.getMessage().isBlank()) {
                message = errorBody.getMessage();
            }
        } catch (Exception ignored) {
            log.debug("Could not parse error body from account-service");
        }
        return new BankException(status, message);
    }
}
