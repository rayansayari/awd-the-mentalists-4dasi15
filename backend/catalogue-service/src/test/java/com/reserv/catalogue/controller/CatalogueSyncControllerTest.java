package com.reserv.catalogue.controller;

import com.reserv.catalogue.client.ProviderClient;
import com.reserv.catalogue.client.UserClient;
import com.reserv.catalogue.client.dto.ProviderPublicProfileDto;
import com.reserv.catalogue.client.dto.UserDto;
import com.reserv.catalogue.dto.ServiceResponse;
import com.reserv.catalogue.entity.ServiceStatus;
import com.reserv.catalogue.exception.GlobalExceptionHandler;
import com.reserv.catalogue.service.CatalogueService;
import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import feign.codec.DecodeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CatalogueSyncControllerTest {

    @Mock
    private CatalogueService catalogueService;

    @Mock
    private UserClient userClient;

    @Mock
    private ProviderClient providerClient;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        CatalogueSyncController controller = new CatalogueSyncController(catalogueService, userClient, providerClient);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/services/sync/user/{id} renvoie 200 avec le DTO utilisateur")
    void getUserByIdSuccess() throws Exception {
        UserDto user = new UserDto(1L, "Khadija", "Bessais", "khadija@reserv.tn", "ADMIN", null, Instant.now(), Instant.now());
        when(userClient.getUserById(1L)).thenReturn(user);

        mockMvc.perform(get("/api/services/sync/user/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    @DisplayName("GET /api/services/{id}/with-provider/{providerId} enrichit la prestation avec le prestataire")
    void getServiceWithProviderSuccess() throws Exception {
        ServiceResponse service = ServiceResponse.builder()
                .id(3L)
                .name("Coupe de cheveux")
                .price(new BigDecimal("25.000"))
                .duration(45)
                .categoryId(2L)
                .status(ServiceStatus.Available)
                .createdAt(LocalDateTime.now())
                .build();
        ProviderPublicProfileDto provider = new ProviderPublicProfileDto(
                5L, 10L, "Salon Bella", "Coiffure pro", 6, "ACTIVE", List.of("Coupe"), List.of("Tunis")
        );

        when(catalogueService.getServiceById(3L)).thenReturn(service);
        when(providerClient.getPublicProfile(5L)).thenReturn(provider);

        mockMvc.perform(get("/api/services/3/with-provider/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service.id").value(3))
                .andExpect(jsonPath("$.provider.id").value(5))
                .andExpect(jsonPath("$.provider.professionalName").value("Salon Bella"));
    }

    @Test
    @DisplayName("FeignException.NotFound est traduit en 404 Not Found")
    void feignNotFoundReturns404() throws Exception {
        Request request = Request.create(Request.HttpMethod.GET, "http://provider-service/api/providers/999/public-profile",
                Map.of(), null, StandardCharsets.UTF_8, null);
        when(providerClient.getPublicProfile(999L))
                .thenThrow(new FeignException.NotFound("Not Found", request, null, Map.of()));

        mockMvc.perform(get("/api/services/sync/provider/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("DecodeException est traduit en 502 Bad Gateway")
    void feignDecodeErrorReturns502() throws Exception {
        Request request = Request.create(Request.HttpMethod.GET, "http://provider-service/api/providers/5/public-profile",
                Map.of(), null, StandardCharsets.UTF_8, null);
        when(providerClient.getPublicProfile(5L))
                .thenThrow(new DecodeException(200, "JSON invalide", request));

        mockMvc.perform(get("/api/services/sync/provider/5"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502));
    }

    @Test
    @DisplayName("RetryableException est traduit en 503 Service Unavailable")
    void feignUnavailableReturns503() throws Exception {
        Request request = Request.create(Request.HttpMethod.GET, "http://provider-service/api/providers/5/public-profile",
                Map.of(), null, StandardCharsets.UTF_8, null);
        when(providerClient.getPublicProfile(5L))
                .thenThrow(new RetryableException(503, "Connection refused", Request.HttpMethod.GET, (Long) null, request));

        mockMvc.perform(get("/api/services/sync/provider/5"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }
}
