package com.awd.provider;

import com.awd.provider.client.CatalogCategoryDto;
import com.awd.provider.client.CatalogServiceDto;
import com.awd.provider.client.ServiceCatalogFeignClient;
import com.awd.provider.client.UserFeignClient;
import com.awd.provider.client.UserInfo;
import com.awd.provider.event.ProviderCreatedEvent;
import com.awd.provider.event.ProviderDeletedEvent;
import com.awd.provider.event.ProviderUpdatedEvent;
import com.awd.provider.exception.ForbiddenException;
import com.awd.provider.exception.ResourceNotFoundException;
import com.awd.provider.exception.ServiceUnavailableException;
import com.awd.provider.repository.ProviderRepository;
import com.awd.provider.repository.SkillRepository;
import feign.Request;
import feign.codec.DecodeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ProviderServiceIntegrationTest.TestJwtConfig.class)
class ProviderServiceIntegrationTest {

    @TestConfiguration
    static class TestJwtConfig {
        @Bean
        @Primary
        JwtDecoder testJwtDecoder() {
            return JwtTestSupport.TEST_JWT_DECODER;
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProviderRepository providerRepository;

    @Autowired
    private SkillRepository skillRepository;

    @MockitoBean
    private UserFeignClient userFeignClient;

    @MockitoBean
    private ServiceCatalogFeignClient serviceCatalogFeignClient;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void cleanDatabase() {
        providerRepository.deleteAll();
        skillRepository.deleteAll();
    }

    @Test
    void fullSyncAndAsyncLifecycle_worksAndPublishesEventsAfterCommit() throws Exception {
        String ownerJwt = JwtTestSupport.token(42L, "sami@servicehub.tn", "PROVIDER");
        String adminJwt = JwtTestSupport.token(1L, "admin@servicehub.tn", "ADMIN");

        UserInfo providerUser = new UserInfo(42L, "Sami", "Trabelsi", "sami@servicehub.tn", "PROVIDER", null);
        when(userFeignClient.getUserById(42L)).thenReturn(providerUser);
        when(userFeignClient.getPublicProfiles(java.util.List.of(42L)))
                .thenReturn(java.util.List.of(new com.awd.provider.client.UserPublicProfile(42L, "Sami", "Trabelsi")));

        CatalogServiceDto catalogService = new CatalogServiceDto(
                1L, "Plomberie", "Reparation fuites", BigDecimal.valueOf(60), 60, 10L, "Available", LocalDateTime.now());
        when(serviceCatalogFeignClient.getServices(false)).thenReturn(List.of(catalogService));
        when(serviceCatalogFeignClient.getServiceById(anyLong())).thenThrow(new ResourceNotFoundException("Not by ID"));
        when(serviceCatalogFeignClient.getCategories()).thenReturn(List.of(
                new CatalogCategoryDto(10L, "Maison", "Services maison", LocalDateTime.now())));

        // 1. Retrieve catalog competencies
        mockMvc.perform(get("/api/skills/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Plomberie"));

        // 2. GET /by-user/{userId} must be read-only (404 when absent, never creates or publishes event)
        mockMvc.perform(get("/api/providers/by-user/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isNotFound());
        verifyNoInteractions(rabbitTemplate);

        // 2b. Create provider via POST /api/providers -> triggers exactly one ProviderCreatedEvent
        String createdJson = mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":42,\"description\":\"Plombier polyvalent\",\"experienceYears\":5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.firstName").value("Sami"))
                .andExpect(jsonPath("$.description").value("Plombier polyvalent"))
                .andExpect(jsonPath("$.experienceYears").value(5))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        Long providerId = com.jayway.jsonpath.JsonPath.parse(createdJson).read("$.id", Long.class);

        // Duplicate POST /api/providers -> 409 Conflict, no extra event
        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":42}"))
                .andExpect(status().isConflict());

        // GET /by-user/{userId} now retrieves existing provider without emitting events
        mockMvc.perform(get("/api/providers/by-user/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(providerId));

        ArgumentCaptor<Object> createdCaptor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, times(1)).convertAndSend(
                eq("servicehub.provider.exchange"), eq("provider.created"),
                createdCaptor.capture(), any(CorrelationData.class));
        ProviderCreatedEvent createdEvent = (ProviderCreatedEvent) createdCaptor.getValue();
        assertThat(createdEvent.providerId()).isEqualTo(providerId);
        assertThat(createdEvent.data().userId()).isEqualTo(42L);
        assertThat(createdEvent.data().professionalName()).isEqualTo("Sami Trabelsi");
        assertThat(createdEvent.data().status()).isEqualTo("PENDING");
        assertThat(createdEvent.data().skills()).isEmpty();
        assertThat(createdEvent.data().serviceZones()).isEmpty();

        // 3. Create skill locally & assign (validated against Service Catalog) -> triggers ProviderUpdatedEvent
        String skillJson = mockMvc.perform(post("/api/skills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Plomberie", "description": "Intervention rapide"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long skillId = com.jayway.jsonpath.JsonPath.parse(skillJson).read("$.id", Long.class);

        mockMvc.perform(post("/api/providers/" + providerId + "/skills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":" + skillId + ",\"experienceLevel\":\"EXPERT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.skillName").value("Plomberie"));

        // 4. Add intervention zone & availability
        mockMvc.perform(post("/api/providers/" + providerId + "/zones")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"city\":\"Tunis\",\"region\":\"Tunis\",\"postalCode\":\"1000\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/providers/" + providerId + "/availabilities")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"MONDAY\",\"startTime\":\"08:00\",\"endTime\":\"17:00\",\"isAvailable\":true}"))
                .andExpect(status().isCreated());

        // 5. Update profile & activate
        mockMvc.perform(put("/api/providers/" + providerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Plombier certifie\",\"experienceYears\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.experienceYears").value(8));

        mockMvc.perform(patch("/api/providers/" + providerId + "/activate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Verify GET /api/providers/{id} (owner) & GET /api/providers (ADMIN)
        mockMvc.perform(get("/api/providers/" + providerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(providerId))
                .andExpect(jsonPath("$.firstName").value("Sami"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(providerId));

        // 6. Verify Booking Service endpoints (no sensitive user fields)
        mockMvc.perform(get("/api/providers/" + providerId + "/booking-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.skills[0].skillName").value("Plomberie"))
                .andExpect(jsonPath("$.zones[0].city").value("Tunis"))
                .andExpect(jsonPath("$.availabilities[0].dayOfWeek").value("MONDAY"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.firstName").doesNotExist())
                .andExpect(jsonPath("$.lastName").doesNotExist());

        mockMvc.perform(get("/api/providers/" + providerId + "/exists"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/providers/999999/exists"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false));

        // Verify suspend -> eligible=false
        mockMvc.perform(patch("/api/providers/" + providerId + "/suspend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(get("/api/providers/" + providerId + "/eligibility")
                        .param("skillId", String.valueOf(skillId))
                        .param("city", "Tunis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(false));

        mockMvc.perform(patch("/api/providers/" + providerId + "/activate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/providers/" + providerId + "/eligibility")
                        .param("skillId", String.valueOf(skillId))
                        .param("city", "Tunis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true))
                .andExpect(jsonPath("$.skillMatched").value(true))
                .andExpect(jsonPath("$.zoneMatched").value(true));

        // 7. Verify Review Service public profile (must not expose sensitive fields like email)
        mockMvc.perform(get("/api/providers/" + providerId + "/public-profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(providerId))
                .andExpect(jsonPath("$.professionalName").value("Sami Trabelsi"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.skills[0]").value("Plomberie"))
                .andExpect(jsonPath("$.serviceZones[0]").value("Tunis"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.availabilities").doesNotExist());

        // Inspect all 6 ProviderUpdatedEvent snapshots (skill, zone, update, activate, suspend, activate)
        ArgumentCaptor<ProviderUpdatedEvent> updatedCaptor = ArgumentCaptor.forClass(ProviderUpdatedEvent.class);
        verify(rabbitTemplate, times(6)).convertAndSend(
                eq("servicehub.provider.exchange"), eq("provider.updated"),
                updatedCaptor.capture(), any(CorrelationData.class));
        ProviderUpdatedEvent lastUpdated = updatedCaptor.getAllValues().get(5);
        assertThat(lastUpdated.providerId()).isEqualTo(providerId);
        assertThat(lastUpdated.data().professionalName()).isEqualTo("Sami Trabelsi");
        assertThat(lastUpdated.data().skills()).containsExactly(skillId);
        assertThat(lastUpdated.data().skillNames()).containsExactly("Plomberie");
        assertThat(lastUpdated.data().serviceZone()).isEqualTo("Tunis");
        assertThat(lastUpdated.data().serviceZones()).containsExactly("Tunis");
        assertThat(lastUpdated.data().status()).isEqualTo("ACTIVE");

        // 8. Delete provider -> triggers exact 1 ProviderDeletedEvent with snapshot
        mockMvc.perform(delete("/api/providers/" + providerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isNoContent());

        ArgumentCaptor<ProviderDeletedEvent> deletedCaptor = ArgumentCaptor.forClass(ProviderDeletedEvent.class);
        verify(rabbitTemplate, times(1)).convertAndSend(
                eq("servicehub.provider.exchange"), eq("provider.deleted"),
                deletedCaptor.capture(), any(CorrelationData.class));
        assertThat(deletedCaptor.getValue().data().skills()).containsExactly(skillId);
        assertThat(deletedCaptor.getValue().data().serviceZones()).containsExactly("Tunis");
    }

    @Test
    void postByUserId_isIdempotentAndDoesNotDuplicateCreationEvents() throws Exception {
        String providerJwt = JwtTestSupport.token(43L, "leila@servicehub.tn", "PROVIDER");
        UserInfo providerUser = new UserInfo(43L, "Leila", "Mansour", "leila@servicehub.tn", "PROVIDER", null);
        when(userFeignClient.getUserById(43L)).thenReturn(providerUser);

        mockMvc.perform(post("/api/providers/by-user/43")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerJwt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(43))
                .andExpect(jsonPath("$.status").value("PENDING"));

        // Second POST /by-user/{userId} returns 200 OK without duplicating DB record or event
        mockMvc.perform(post("/api/providers/by-user/43")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(43));

        verify(rabbitTemplate, times(1)).convertAndSend(
                eq("servicehub.provider.exchange"), eq("provider.created"),
                any(ProviderCreatedEvent.class), any(CorrelationData.class));
    }

    @Test
    void errorHandling_rejectsInvalidUserAndUnavailableServicesWithoutPublishingEvents() throws Exception {
        String adminJwt = JwtTestSupport.token(1L, "admin@servicehub.tn", "ADMIN");

        // User not found -> 404
        when(userFeignClient.getUserById(999L)).thenThrow(new ResourceNotFoundException("Missing"));
        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":999}"))
                .andExpect(status().isNotFound());

        // Unauthorized / Forbidden from User Service -> 403
        when(userFeignClient.getUserById(100L)).thenThrow(new ForbiddenException("Denied"));
        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":100}"))
                .andExpect(status().isForbidden());

        // User Service unavailable -> 503
        when(userFeignClient.getUserById(101L)).thenThrow(new ServiceUnavailableException("Down"));
        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":101}"))
                .andExpect(status().isServiceUnavailable());

        // Non-PROVIDER role -> 400
        when(userFeignClient.getUserById(102L))
                .thenReturn(new UserInfo(102L, "Ali", "Client", "ali@test.tn", "CLIENT", null));
        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":102}"))
                .andExpect(status().isBadRequest());

        // Malformed JSON from remote service (DecodeException) -> 502 Bad Gateway
        Request dummyReq = Request.create(Request.HttpMethod.GET, "/api/v1/users/103",
                java.util.Collections.emptyMap(), null, java.nio.charset.StandardCharsets.UTF_8, null);
        when(userFeignClient.getUserById(103L))
                .thenThrow(new DecodeException(200, "Invalid JSON", dummyReq));
        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":103}"))
                .andExpect(status().isBadGateway());

        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void skillValidation_rejectsUnknownCatalogSkillAndHandlesCatalogOutage() throws Exception {
        String providerJwt = JwtTestSupport.token(50L, "nadia@test.tn", "PROVIDER");
        when(userFeignClient.getUserById(50L))
                .thenReturn(new UserInfo(50L, "Nadia", "Pro", "nadia@test.tn", "PROVIDER", null));

        String providerJson = mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":50}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long providerId = com.jayway.jsonpath.JsonPath.parse(providerJson).read("$.id", Long.class);
        reset(rabbitTemplate);

        String skillJson = mockMvc.perform(post("/api/skills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"SkillInexistante\",\"description\":\"Test\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long skillId = com.jayway.jsonpath.JsonPath.parse(skillJson).read("$.id", Long.class);

        // Catalog returns 404 and empty lists -> skill rejected with 400
        when(serviceCatalogFeignClient.getServiceById(skillId)).thenThrow(new ResourceNotFoundException("Not found"));
        when(serviceCatalogFeignClient.getServices(false)).thenReturn(List.of());
        when(serviceCatalogFeignClient.getCategories()).thenReturn(List.of());

        mockMvc.perform(post("/api/providers/" + providerId + "/skills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":" + skillId + ",\"experienceLevel\":\"JUNIOR\"}"))
                .andExpect(status().isBadRequest());

        // Catalog unavailable -> 503
        doThrow(new ServiceUnavailableException("Catalog down"))
                .when(serviceCatalogFeignClient).getServiceById(skillId);
        mockMvc.perform(post("/api/providers/" + providerId + "/skills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":" + skillId + ",\"experienceLevel\":\"JUNIOR\"}"))
                .andExpect(status().isServiceUnavailable());

        verifyNoInteractions(rabbitTemplate);
    }
}
