package com.reserv.booking.exception;

/**
 * Exception levée lorsqu'un microservice distant requis est indisponible ou en erreur technique (HTTP 503).
 */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
