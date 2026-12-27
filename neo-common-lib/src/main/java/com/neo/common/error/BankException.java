package com.neo.common.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class BankException extends RuntimeException {

    private final HttpStatus status;

    public BankException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
