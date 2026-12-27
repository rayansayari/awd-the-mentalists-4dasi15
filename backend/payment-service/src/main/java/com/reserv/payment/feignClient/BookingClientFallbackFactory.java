package com.reserv.payment.feignClient;

import com.reserv.payment.dto.BookingDto;
import com.reserv.payment.exception.RemoteResourceNotFoundException;
import feign.FeignException;
import feign.codec.DecodeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class BookingClientFallbackFactory implements FallbackFactory<BookingClient> {

    private static final Logger log = LoggerFactory.getLogger(BookingClientFallbackFactory.class);

    @Override
    public BookingClient create(Throwable cause) {
        return (authorization, id) -> {
            // Erreurs métier ou format illisible : on les laisse remonter (401 / 403 / 404 / 502)
            for (Throwable t = cause; t != null; t = t.getCause()) {
                if (t instanceof RemoteResourceNotFoundException rn) {
                    throw rn;
                }
                if (t instanceof FeignException.NotFound nf) {
                    throw nf;
                }
                if (t instanceof FeignException.Unauthorized || t instanceof FeignException.Forbidden) {
                    throw (FeignException) t;
                }
                if (t instanceof DecodeException de) {
                    throw de;
                }
            }
            // booking-service injoignable, trop lent ou circuit ouvert : mode dégradé
            log.warn("FALLBACK booking-service pour l'id {} : {}", id, cause.toString());
            return new BookingDto(id, null, null, null, null, null);
        };
    }
}