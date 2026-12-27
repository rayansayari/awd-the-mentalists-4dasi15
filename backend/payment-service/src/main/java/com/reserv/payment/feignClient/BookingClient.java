package com.reserv.payment.feignClient;

import com.reserv.payment.dto.BookingDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(
        name = "booking-service",
        url = "${booking-service.url:}",
        fallbackFactory = BookingClientFallbackFactory.class
)
public interface BookingClient {

    @GetMapping("/api/bookings/{id}")
    BookingDto findById(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable("id") Long id);
}