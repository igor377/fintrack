package com.fintrack.demo.auth.exception;

import com.fintrack.demo.shared.exception.UnauthorizedException;

public class InvalidCredentialsException extends UnauthorizedException {
    public InvalidCredentialsException() {
        super("Invalid email or password.");
    }
    
}
