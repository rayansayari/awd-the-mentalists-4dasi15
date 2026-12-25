package com.reserv.payment.feignClient;

import com.reserv.payment.dto.BookingDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "booking-service",
        url = "${booking-service.url:}",
        fallbackFactory = BookingClientFallbackFactory.class
)
public interface BookingClient {

    @GetMapping("/api/bookings/{id}")
    BookingDto findById(@PathVariable("id") Long id);
}