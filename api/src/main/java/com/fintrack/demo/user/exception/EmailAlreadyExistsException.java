package com.fintrack.demo.user.exception;

import com.fintrack.demo.shared.exception.ConflictException;

public class EmailAlreadyExistsException extends ConflictException {
    public EmailAlreadyExistsException() {
        super("Email already exists");
    }
    
}
