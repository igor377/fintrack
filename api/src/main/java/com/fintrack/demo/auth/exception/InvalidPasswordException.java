package com.fintrack.demo.auth.exception;

import org.springframework.http.HttpStatus;

import com.fintrack.demo.shared.exception.ApiException;

public class InvalidPasswordException extends ApiException {
    
    public InvalidPasswordException(String message) {
        super(HttpStatus.BAD_REQUEST, "Invalid Password", message);
    }
    
}
