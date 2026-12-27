package com.neo.common.error;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BankException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
