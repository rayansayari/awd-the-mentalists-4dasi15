package com.awd.provider;

import com.awd.provider.exception.ServiceUnavailableException;
import com.awd.provider.client.UserPublicProfile;
import com.awd.provider.client.CatalogServiceDto;
import com.awd.provider.client.ServiceCatalogFeignClient;
import com.awd.provider.client.UserFeignClient;
import com.awd.provider.client.UserInfo;
import com.awd.provider.entity.InterventionZone;
import com.awd.provider.entity.Provider;
import com.awd.provider.entity.Skill;
import com.awd.provider.enums.ProviderStatus;
import com.awd.provider.repository.InterventionZoneRepository;
import com.awd.provider.repository.ProviderRepository;
import com.awd.provider.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import java.security.KeyPair;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ProviderSecurityIntegrationTest.TestJwtConfig.class)
class ProviderSecurityIntegrationTest {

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

    @Autowired
    private InterventionZoneRepository zoneRepository;

    @MockitoBean
    private UserFeignClient userFeignClient;

    @MockitoBean
    private ServiceCatalogFeignClient serviceCatalogFeignClient;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private Provider ownerProvider;
    private Skill plomberie;
    private InterventionZone ownerZone;

    @BeforeEach
    void setup() {
        providerRepository.deleteAll();
        skillRepository.deleteAll();

        Provider p = new Provider();
        p.setUserId(42L);
        p.setDescription("Initial");
        p.setExperienceYears(3);
        p.setStatus(ProviderStatus.PENDING);
        ownerProvider = providerRepository.save(p);

        Skill skill = new Skill();
        skill.setName("Plomberie");
        skill.setDescription("Fuites");
        plomberie = skillRepository.save(skill);

        InterventionZone z = new InterventionZone();
        z.setProvider(ownerProvider);
        z.setCity("Tunis");
        ownerZone = zoneRepository.save(z);

        when(userFeignClient.getUserById(42L))
                .thenReturn(new UserInfo(42L, "Sami", "Trabelsi", "sami@servicehub.tn", "PROVIDER", null));
        when(userFeignClient.getUserById(77L))
                .thenReturn(new UserInfo(77L, "Yasmine", "BenAli", "yasmine@servicehub.tn", "PROVIDER", null));
        when(serviceCatalogFeignClient.getServiceById(plomberie.getId()))
                .thenReturn(new CatalogServiceDto(plomberie.getId(), "Plomberie", "Desc", BigDecimal.TEN, 60, 1L, "Available", LocalDateTime.now()));
    }

    @Test
    void rejectsMissingInvalidAndExpiredJwt() throws Exception {
        // Missing JWT -> 401
        mockMvc.perform(get("/api/providers/" + ownerProvider.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/providers/" + ownerProvider.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Hack\",\"experienceYears\":1}"))
                .andExpect(status().isUnauthorized());

        // Invalid signature JWT -> 401
        KeyPair otherKeyPair = JwtTestSupport.generateRsaKeyPair();
        String forged = JwtTestSupport.tokenWithKeyPair(otherKeyPair, 42L, "sami@servicehub.tn", "ADMIN", 60_000L, null);
        mockMvc.perform(get("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized());

        // Expired JWT -> 401
        String expired = JwtTestSupport.expiredToken(42L, "sami@servicehub.tn", "PROVIDER");
        mockMvc.perform(get("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        // Invalid Bearer token rejected even on public endpoint -> 401
        mockMvc.perform(get("/api/providers/" + ownerProvider.getId() + "/public-profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer malformed.token.value"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void allowsPublicProfileAndBookingInfoWithoutJwt() throws Exception {
        mockMvc.perform(get("/api/providers/" + ownerProvider.getId() + "/public-profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ownerProvider.getId()))
                .andExpect(jsonPath("$.email").doesNotExist());

        mockMvc.perform(get("/api/providers/" + ownerProvider.getId() + "/booking-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ownerProvider.getId()))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void providerCanAccessAndManageOwnProfileButNotAnotherProviderOrImpersonate() throws Exception {
        String ownerJwt = JwtTestSupport.token(42L, "sami@servicehub.tn", "PROVIDER");
        String otherProviderJwt = JwtTestSupport.token(99L, "other@servicehub.tn", "PROVIDER");
        String clientJwt = JwtTestSupport.token(105L, "client@servicehub.tn", "CLIENT");

        // Owner accesses own profile -> 200
        mockMvc.perform(get("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(42));

        mockMvc.perform(get("/api/providers/by-user/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk());

        // Owner cannot list all providers (ADMIN only) -> 403
        mockMvc.perform(get("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isForbidden());

        // Impersonation blocked: provider 42 cannot create profile for userId 77 -> 403
        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":77}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/providers/by-user/77")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isForbidden());

        // CLIENT cannot create a provider profile -> 403
        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + clientJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":105}"))
                .andExpect(status().isForbidden());

        // Other provider cannot read or modify owner's profile/status/skills/zones -> 403
        mockMvc.perform(get("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherProviderJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherProviderJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Hijack\",\"experienceYears\":9}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/providers/" + ownerProvider.getId() + "/activate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherProviderJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/providers/" + ownerProvider.getId() + "/skills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherProviderJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":" + plomberie.getId() + ",\"experienceLevel\":\"EXPERT\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/providers/" + ownerProvider.getId() + "/zones/" + ownerZone.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherProviderJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"city\":\"Sfax\"}"))
                .andExpect(status().isForbidden());

        // Unauthorized deletion -> 403
        mockMvc.perform(delete("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherProviderJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + clientJwt))
                .andExpect(status().isForbidden());

        // Owner CAN update, activate, add skill, add zone -> 200 / 201
        mockMvc.perform(put("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Plombier pro\",\"experienceYears\":6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Plombier pro"));
        mockMvc.perform(patch("/api/providers/" + ownerProvider.getId() + "/activate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(post("/api/providers/" + ownerProvider.getId() + "/skills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":" + plomberie.getId() + ",\"experienceLevel\":\"EXPERT\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void adminCanManageAndDeleteAnyProviderAndCreateForAnotherUser() throws Exception {
        String adminJwt = JwtTestSupport.token(1L, "admin@servicehub.tn", "ADMIN");

        mockMvc.perform(get("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ownerProvider.getId()));

        mockMvc.perform(post("/api/providers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":77}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(77));

        mockMvc.perform(patch("/api/providers/" + ownerProvider.getId() + "/activate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/providers/" + ownerProvider.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isNoContent());
    }

    @Test
    void publicDirectory_listsOnlyActiveProvidersWithoutPrivateData() throws Exception {
        Provider active = new Provider();
        active.setUserId(77L);
        active.setDescription("Electricienne");
        active.setExperienceYears(8);
        active.setStatus(ProviderStatus.ACTIVE);
        active = providerRepository.save(active);
        when(userFeignClient.getPublicProfiles(List.of(77L)))
                .thenReturn(List.of(new UserPublicProfile(77L, "Yasmine", "BenAli")));
        String client = "Bearer " + JwtTestSupport.token(5L, "client@servicehub.tn", "CLIENT");

        mockMvc.perform(get("/api/providers/public")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/providers/public").header(HttpHeaders.AUTHORIZATION, client))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(active.getId()))
                .andExpect(jsonPath("$[0].professionalName").value("Yasmine BenAli"))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].email").doesNotExist());

        // La liste complete (avec emails) reste reservee a l'ADMIN
        mockMvc.perform(get("/api/providers").header(HttpHeaders.AUTHORIZATION, client))
                .andExpect(status().isForbidden());
    }

    @Test
    void publicDirectory_staysAvailableWhenUserServiceFails() throws Exception {
        ownerProvider.setStatus(ProviderStatus.ACTIVE);
        providerRepository.save(ownerProvider);
        when(userFeignClient.getPublicProfiles(List.of(42L))).thenThrow(new ServiceUnavailableException("Down"));

        mockMvc.perform(get("/api/providers/public").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + JwtTestSupport.token(5L, "client@servicehub.tn", "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].professionalName").value("Provider #" + ownerProvider.getId()));
    }
}
