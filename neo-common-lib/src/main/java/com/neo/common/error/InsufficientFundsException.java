package com.neo.common.error;

import org.springframework.http.HttpStatus;

public class InsufficientFundsException extends BankException {

    public InsufficientFundsException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
