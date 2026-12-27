package com.reserv.review.client;

import com.reserv.review.exception.ForbiddenException;
import com.reserv.review.exception.UnauthorizedException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookingClientTest {

    private HttpServer server;
    private BookingClient client;

    /** Faux Booking Service : 401 sans jeton, 200 pour « Bearer client », 403 sinon. */
    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/bookings/5", exchange -> {
            String token = exchange.getRequestHeaders().getFirst("Authorization");
            byte[] body = "{\"id\":5,\"clientId\":7,\"status\":\"COMPLETED\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(token == null ? 401 : token.equals("Bearer client") ? 200 : 403, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        client = new BookingClient("http://127.0.0.1:" + server.getAddress().getPort(), true);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        server.stop(0);
    }

    @Test
    @DisplayName("Relaie le jeton de la requête au Booking Service et traduit 401 et 403")
    void relaysToken() {
        assertThrows(UnauthorizedException.class, () -> client.findById(5L));

        withToken("Bearer client");
        assertEquals(7L, client.findById(5L).orElseThrow().getClientId());

        withToken("Bearer autre");
        assertThrows(ForbiddenException.class, () -> client.findById(5L));
    }

    private void withToken(String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", authorization);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
