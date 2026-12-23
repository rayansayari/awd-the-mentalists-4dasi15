package com.awd.provider;

import com.awd.provider.client.CatalogCategoryDto;
import com.awd.provider.client.CatalogServiceDto;
import com.awd.provider.client.ServiceCatalogClient;
import com.awd.provider.client.ServiceCatalogFeignClient;
import com.awd.provider.client.UserClient;
import com.awd.provider.client.UserFeignClient;
import com.awd.provider.client.UserInfo;
import com.awd.provider.config.FeignConfig;
import com.awd.provider.config.RabbitMQConfig;
import com.awd.provider.exception.BadRequestException;
import com.awd.provider.exception.ForbiddenException;
import com.awd.provider.exception.ResourceNotFoundException;
import com.awd.provider.exception.ServiceUnavailableException;
import feign.FeignException;
import feign.Request;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import feign.Response;
import feign.Target;
import feign.codec.ErrorDecoder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FeignClientConfigUnitTest {

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void feignInterceptor_forwardsBearerTokenOnlyToUserService() {
        FeignConfig config = new FeignConfig();
        RequestInterceptor interceptor = config.authorizationForwardingInterceptor();

        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        servletRequest.addHeader(HttpHeaders.AUTHORIZATION, "Bearer test-jwt-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(servletRequest));

        RequestTemplate userTemplate = new RequestTemplate();
        userTemplate.feignTarget(new Target.HardCodedTarget<>(UserFeignClient.class, "user-service", "http://localhost:8081"));
        interceptor.apply(userTemplate);
        assertThat(userTemplate.headers().get(HttpHeaders.AUTHORIZATION)).containsExactly("Bearer test-jwt-token");

        RequestTemplate catalogTemplate = new RequestTemplate();
        catalogTemplate.feignTarget(new Target.HardCodedTarget<>(ServiceCatalogFeignClient.class, "catalogue-service", "http://localhost:8092"));
        interceptor.apply(catalogTemplate);
        assertThat(catalogTemplate.headers()).doesNotContainKey(HttpHeaders.AUTHORIZATION);

        assertThat(UserFeignClient.class.getAnnotation(FeignClient.class).name()).isEqualTo("user-service");
        assertThat(ServiceCatalogFeignClient.class.getAnnotation(FeignClient.class).name()).isEqualTo("catalogue-service");

        MockHttpServletRequest basicRequest = new MockHttpServletRequest();
        basicRequest.addHeader(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(basicRequest));

        RequestTemplate nonBearerTemplate = new RequestTemplate();
        nonBearerTemplate.feignTarget(new Target.HardCodedTarget<>(UserFeignClient.class, "user-service", "http://localhost:8081"));
        interceptor.apply(nonBearerTemplate);
        assertThat(nonBearerTemplate.headers()).doesNotContainKey(HttpHeaders.AUTHORIZATION);
    }

    @Test
    void feignErrorDecoder_mapsHttpStatusCodesCorrectly() {
        ErrorDecoder decoder = new FeignConfig().feignErrorDecoder();
        Request dummyRequest = Request.create(Request.HttpMethod.GET, "/test", Collections.emptyMap(), null, StandardCharsets.UTF_8, null);

        assertThat(decoder.decode("UserFeignClient#getUserById", response(dummyRequest, 400)))
                .isInstanceOf(BadRequestException.class);
        assertThat(decoder.decode("UserFeignClient#getUserById", response(dummyRequest, 401)))
                .isInstanceOf(ForbiddenException.class);
        assertThat(decoder.decode("UserFeignClient#getUserById", response(dummyRequest, 403)))
                .isInstanceOf(ForbiddenException.class);
        assertThat(decoder.decode("UserFeignClient#getUserById", response(dummyRequest, 404)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(decoder.decode("UserFeignClient#getUserById", response(dummyRequest, 500)))
                .isInstanceOf(ServiceUnavailableException.class);
        assertThat(decoder.decode("UserFeignClient#getUserById", response(dummyRequest, 503)))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void userClient_handlesSuccessNotFoundForbiddenAndFeignFailures() {
        UserFeignClient feign = mock(UserFeignClient.class);
        UserClient client = new UserClient(feign);

        UserInfo user = new UserInfo(1L, "Aymen", "Test", "a@test.tn", "PROVIDER", null);
        when(feign.getUserById(1L)).thenReturn(user);
        assertThat(client.findById(1L)).contains(user);

        when(feign.getUserById(2L)).thenThrow(new ResourceNotFoundException("Not found"));
        assertThat(client.findById(2L)).isEmpty();
        assertThat(client.findByIdQuietly(2L)).isEmpty();

        when(feign.getUserById(3L)).thenThrow(new ForbiddenException("Forbidden"));
        assertThatThrownBy(() -> client.findById(3L)).isInstanceOf(ForbiddenException.class);
        assertThat(client.findByIdQuietly(3L)).isEmpty();

        Request req = Request.create(Request.HttpMethod.GET, "/api/v1/users/4", Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
        when(feign.getUserById(4L)).thenThrow(new FeignException.ServiceUnavailable("Timeout", req, null, null));
        assertThatThrownBy(() -> client.findById(4L)).isInstanceOf(ServiceUnavailableException.class);
        assertThat(client.findByIdQuietly(4L)).isEmpty();
    }

    @Test
    void serviceCatalogClient_validatesByIdServiceNameOrCategoryAndRejectsInvalid() {
        ServiceCatalogFeignClient feign = mock(ServiceCatalogFeignClient.class);
        ServiceCatalogClient client = new ServiceCatalogClient(feign, true);

        CatalogServiceDto available = new CatalogServiceDto(
                10L, "Plomberie", "Desc", BigDecimal.TEN, 60, 1L, "Available", LocalDateTime.now());
        when(feign.getServiceById(10L)).thenReturn(available);
        assertThatNoException().isThrownBy(() -> client.verifySkillExistsInCatalog(10L, "Autre"));

        CatalogServiceDto unavailable = new CatalogServiceDto(
                11L, "Ancien", "Desc", BigDecimal.TEN, 60, 1L, "Inavailable", LocalDateTime.now());
        when(feign.getServiceById(11L)).thenReturn(unavailable);
        assertThatThrownBy(() -> client.verifySkillExistsInCatalog(11L, "Ancien"))
                .isInstanceOf(BadRequestException.class);

        when(feign.getServiceById(99L)).thenThrow(new ResourceNotFoundException("404"));
        when(feign.getServices(false)).thenReturn(List.of(available));
        when(feign.getCategories()).thenReturn(List.of(new CatalogCategoryDto(5L, "Electricite", "Cat", LocalDateTime.now())));

        // Matches service name ("Plomberie") and category name ("Electricite")
        assertThatNoException().isThrownBy(() -> client.verifySkillExistsInCatalog(99L, "plomberie"));
        assertThatNoException().isThrownBy(() -> client.verifySkillExistsInCatalog(99L, "Electricite"));

        // Unknown skill -> 400 BadRequestException
        assertThatThrownBy(() -> client.verifySkillExistsInCatalog(99L, "Inconnue"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rabbitMQConfig_declaresExpectedExchangeQueuesDlqAndBindings() {
        RabbitMQConfig config = new RabbitMQConfig();
        ReflectionTestUtils.setField(config, "providerExchangeName", "servicehub.provider.exchange");
        ReflectionTestUtils.setField(config, "providerDlxName", "servicehub.provider.dlx");
        ReflectionTestUtils.setField(config, "bookingQueueName", "booking.provider.queue");
        ReflectionTestUtils.setField(config, "reviewQueueName", "review.provider.queue");
        ReflectionTestUtils.setField(config, "bookingDlqName", "booking.provider.dlq");
        ReflectionTestUtils.setField(config, "reviewDlqName", "review.provider.dlq");

        TopicExchange exchange = config.providerExchange();
        DirectExchange dlx = config.providerDlx();
        Queue bookingQueue = config.bookingProviderQueue();
        Queue reviewQueue = config.reviewProviderQueue();
        Queue bookingDlq = config.bookingProviderDlq();
        Queue reviewDlq = config.reviewProviderDlq();
        Binding bookingBinding = config.bookingProviderBinding(bookingQueue, exchange);
        Binding reviewBinding = config.reviewProviderBinding(reviewQueue, exchange);

        assertThat(exchange.getName()).isEqualTo("servicehub.provider.exchange");
        assertThat(exchange.isDurable()).isTrue();
        assertThat(dlx.getName()).isEqualTo("servicehub.provider.dlx");
        assertThat(bookingQueue.getArguments()).containsEntry("x-dead-letter-exchange", "servicehub.provider.dlx");
        assertThat(reviewQueue.getArguments()).containsEntry("x-dead-letter-exchange", "servicehub.provider.dlx");
        assertThat(bookingDlq.getName()).isEqualTo("booking.provider.dlq");
        assertThat(reviewDlq.getName()).isEqualTo("review.provider.dlq");
        assertThat(bookingBinding.getRoutingKey()).isEqualTo("provider.*");
        assertThat(reviewBinding.getRoutingKey()).isEqualTo("provider.*");
    }

    private Response response(Request request, int status) {
        return Response.builder()
                .status(status)
                .reason("Status " + status)
                .request(request)
                .headers(Collections.emptyMap())
                .build();
    }
}
