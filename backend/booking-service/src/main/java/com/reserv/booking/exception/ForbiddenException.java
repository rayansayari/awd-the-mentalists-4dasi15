package com.reserv.booking.exception;

/**
 * Exception levée lorsque l'accès est refusé par les règles d'autorisation (HTTP 403).
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
