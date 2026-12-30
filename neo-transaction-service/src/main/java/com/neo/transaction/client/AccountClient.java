package com.neo.transaction.client;

import com.neo.common.dto.ApiResponse;
import com.neo.common.error.BankException;
import com.neo.common.error.ResourceNotFoundException;
import com.neo.transaction.dto.AccountDto;
import com.neo.transaction.dto.BalanceAdjustPayload;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

@Slf4j
@Component
public class AccountClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AccountClient(
            RestTemplate restTemplate,
            @Value("${neo.account-service.base-url:http://localhost:8081}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    public AccountDto getAccount(Long accountId) {
        String url = baseUrl + "/api/v1/accounts/" + accountId;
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
            log.error("Account Service unreachable at {}", url, ex);
            throw new BankException(HttpStatus.SERVICE_UNAVAILABLE, "Account Service is currently unavailable");
        }
    }

    public AccountDto adjustBalance(Long accountId, String type, BigDecimal amount) {
        String url = baseUrl + "/api/v1/accounts/" + accountId + "/balance-adjust";
        BalanceAdjustPayload payload = new BalanceAdjustPayload(type, amount);
        try {
            ResponseEntity<ApiResponse<AccountDto>> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    new HttpEntity<>(payload),
                    new ParameterizedTypeReference<>() {}
            );
            ApiResponse<AccountDto> body = response.getBody();
            if (body == null || body.getData() == null) {
                throw new BankException(HttpStatus.INTERNAL_SERVER_ERROR, "Empty response from Account Service");
            }
            return body.getData();
        } catch (HttpStatusCodeException ex) {
            throw translateHttpError(ex);
        } catch (ResourceAccessException ex) {
            log.error("Account Service unreachable at {}", url, ex);
            throw new BankException(HttpStatus.SERVICE_UNAVAILABLE, "Account Service is currently unavailable");
        }
    }

    private BankException translateHttpError(HttpStatusCodeException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) status = HttpStatus.BAD_GATEWAY;
        String message = ex.getMessage();
        try {
            JsonNode node = objectMapper.readTree(ex.getResponseBodyAsString());
            if (node.hasNonNull("message")) {
                message = node.get("message").asText();
            }
        } catch (Exception ignored) {
            // Keep default message
        }
        return new BankException(status, message);
    }
}
