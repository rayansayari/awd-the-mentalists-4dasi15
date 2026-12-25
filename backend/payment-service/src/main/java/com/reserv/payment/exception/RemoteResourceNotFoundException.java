package com.reserv.payment.exception;

public class RemoteResourceNotFoundException extends RuntimeException {
    public RemoteResourceNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}