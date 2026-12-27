package com.reserv.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakTokenIntrospectionFilterTest {

    private KeycloakTokenIntrospectionFilter filterReturning(String jsonBody) {
        ExchangeFunction exchangeFunction = request -> Mono.just(
                ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body(jsonBody)
                        .build()
        );
        return new KeycloakTokenIntrospectionFilter(
                WebClient.builder().exchangeFunction(exchangeFunction),
                true,
                "http://keycloak:8080/realms/servicehub/protocol/openid-connect/token/introspect",
                "servicehub-backend",
                "secret"
        );
    }

    @Test
    void allowsActiveBearerToken() {
        KeycloakTokenIntrospectionFilter filter = filterReturning("{\"active\":true}");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"));
        AtomicBoolean forwarded = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            forwarded.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded).isTrue();
    }

    @Test
    void rejectsRevokedBearerTokenWith401() {
        KeycloakTokenIntrospectionFilter filter = filterReturning("{\"active\":false}");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer revoked-token"));
        AtomicBoolean forwarded = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            forwarded.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded).isFalse();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void skipsRequestsWithoutBearerHeaderOrOnPublicAuthEndpoints() {
        KeycloakTokenIntrospectionFilter filter = filterReturning("{\"active\":false}");
        AtomicBoolean forwarded = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            forwarded.set(true);
            return Mono.empty();
        };

        filter.filter(MockServerWebExchange.from(MockServerHttpRequest.get("/api/services")), chain).block();
        assertThat(forwarded).isTrue();

        forwarded.set(false);
        filter.filter(MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/login")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer old-token")), chain).block();
        assertThat(forwarded).isTrue();
    }
}
