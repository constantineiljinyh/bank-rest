package com.paatom.bankrest.exception;

public class ValidationException extends RuntimeException {
    public ValidationException(String msg) { super(msg); }
}