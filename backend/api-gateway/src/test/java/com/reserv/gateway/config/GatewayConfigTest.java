package com.reserv.gateway.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Chaque chemin public doit mener au nom sous lequel le service s'enregistre dans Eureka. */
@SpringBootTest(properties = "eureka.client.enabled=false")
class GatewayConfigTest {

    @Autowired
    private RouteLocator routeLocator;

    @ParameterizedTest
    @CsvSource({
            "/api/services, catalogue-service",
            "/api/services/search, catalogue-service",
            "/api/services/3/status, catalogue-service",
            "/api/categories, catalogue-service",
            "/api/categories/1, catalogue-service",
            "/api/v1/auth/login, user-service",
            "/api/v1/users/me, user-service",
            "/api/providers/public, provider-service",
            "/api/skills/catalog, provider-service",
            "/api/bookings/1, booking-service",
            "/api/payments, payment-service",
            "/api/reviews/provider/1, review-service",
            "/api/notifications/user/1, notification-service"
    })
    void routesEachPathToItsService(String path, String service) {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));

        List<String> targets = routeLocator.getRoutes()
                .filterWhen(route -> Mono.from(route.getPredicate().apply(exchange)))
                .map(Route::getUri)
                .map(Object::toString)
                .collectList()
                .block();

        assertThat(targets).containsExactly("lb://" + service);
    }
}
