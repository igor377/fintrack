package com.fintrack.demo.auth.exception;

import org.springframework.http.HttpStatus;

import com.fintrack.demo.shared.exception.ApiException;

public class AccountLockedException extends ApiException {

    public AccountLockedException(String message) {
        super(HttpStatus.LOCKED, "Account Locked", message);
    }
    
}
