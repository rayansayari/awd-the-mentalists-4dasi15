package com.awd.monolith.notification.exception;

/**
 * Thrown when a requested notification or user notification resource does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
