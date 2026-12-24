package com.reserv.booking.exception;

/**
 * Exception levée lorsque l'appelant n'est pas authentifié auprès du service distant (HTTP 401).
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
