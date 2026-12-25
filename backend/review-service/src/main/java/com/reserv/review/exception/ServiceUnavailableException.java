package com.reserv.review.exception;

/**
 * Exception levée lorsqu'un service dont dépend le Review Service est injoignable (HTTP 503).
 */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
