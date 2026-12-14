package com.fintrack.demo.auth.exception;

import org.springframework.http.HttpStatus;

import com.fintrack.demo.shared.exception.ApiException;

public class InvalidResetTokenException extends ApiException {
    public InvalidResetTokenException(String message) {
        super(HttpStatus.BAD_REQUEST, "Invalid reset token", message);
    }
    
}
