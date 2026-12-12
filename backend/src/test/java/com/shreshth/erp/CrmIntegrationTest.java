package com.shreshth.erp;

import com.shreshth.erp.auth.AuthDtos;
import com.shreshth.erp.auth.Role;
import com.shreshth.erp.auth.User;
import com.shreshth.erp.auth.UserRepository;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.crm.CrmDtos;
import com.shreshth.erp.crm.InteractionType;
import com.shreshth.erp.crm.LeadSource;
import com.shreshth.erp.crm.LeadStage;
import com.shreshth.erp.masters.entity.CustomerCategory;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class CrmIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @LocalServerPort
    private int port;

    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private RestClient client;

    @BeforeEach
    void setUp() {
        client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(_ -> true, (_, _) -> {})
                .build();

        if (tenantRepository.findByCodeIgnoreCase("CRM_A").isEmpty()) {
            Tenant a = new Tenant();
            a.setCode("CRM_A");
            a.setName("CRM Mill A");
            a = tenantRepository.save(a);
            createUser(a.getId(), "crm_admin_a", Role.ADMIN, passwordEncoder.encode("StrongPass@123"));
        }

        if (tenantRepository.findByCodeIgnoreCase("CRM_B").isEmpty()) {
            Tenant b = new Tenant();
            b.setCode("CRM_B");
            b.setName("CRM Mill B");
            b = tenantRepository.save(b);
            createUser(b.getId(), "crm_admin_b", Role.ADMIN, passwordEncoder.encode("StrongPass@123"));
        }
    }

    private void createUser(UUID tenantId, String username, Role role, String hash) {
        User u = new User();
        u.setTenantId(tenantId);
        u.setUsername(username);
        u.setEmail(username + "@crm.local");
        u.setFullName(username);
        u.setPasswordHash(hash);
        u.setRole(role);
        u.setActive(true);
        userRepository.save(u);
    }

    private String login(String tenantCode, String username) {
        ResponseEntity<AuthDtos.AuthResponse> resp = client.post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AuthDtos.LoginRequest(tenantCode, username, "StrongPass@123"))
                .retrieve()
                .toEntity(AuthDtos.AuthResponse.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        return resp.getBody().accessToken();
    }

    @Test
    void verifiesLeadPipelineFollowUpsConversionCustomer360AndTenantIsolation() {
        String tokenA = login("CRM_A", "crm_admin_a");
        String tokenB = login("CRM_B", "crm_admin_b");

        LocalDate overdueDate = LocalDate.now().minusDays(2);
        LocalDate upcomingDate = LocalDate.now().plusDays(3);

        // 1. Create Lead in Tenant A
        ResponseEntity<CrmDtos.LeadDto> createResp = client.post()
                .uri("/api/v1/crm/leads")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CrmDtos.CreateLeadRequest(
                        "Metro Chakki Distributors",
                        "Anil Gupta",
                        "9811122334",
                        "anil@metrochakki.in",
                        "Jaipur",
                        "Rajasthan North",
                        "08",
                        "",
                        LeadSource.FIELD_VISIT,
                        new BigDecimal("12000.000"),
                        new BigDecimal("432000.00"),
                        overdueDate,
                        "Interested in 5kg and 10kg retail packs"))
                .retrieve()
                .toEntity(CrmDtos.LeadDto.class);
        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        CrmDtos.LeadDto lead = createResp.getBody();
        assertThat(lead).isNotNull();
        assertThat(lead.stage()).isEqualTo(LeadStage.NEW);
        assertThat(lead.leadCode()).startsWith("LEAD-");

        // 2. Advance lead stage to QUALIFIED
        ResponseEntity<CrmDtos.LeadDto> stageResp = client.post()
                .uri("/api/v1/crm/leads/" + lead.id() + "/stage")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CrmDtos.UpdateStageRequest(LeadStage.QUALIFIED, "Sample bags approved"))
                .retrieve()
                .toEntity(CrmDtos.LeadDto.class);
        assertThat(stageResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(stageResp.getBody().stage()).isEqualTo(LeadStage.QUALIFIED);

        // 3. Verify overdue follow-up appears
        ResponseEntity<List<CrmDtos.FollowUpDto>> overdueResp = client.get()
                .uri("/api/v1/crm/follow-ups")
                .header("Authorization", "Bearer " + tokenA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(overdueResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(overdueResp.getBody())
                .anySatisfy(f -> {
                    assertThat(f.targetId()).isEqualTo(lead.id());
                    assertThat(f.overdue()).isTrue();
                    assertThat(f.followUpDate()).isEqualTo(overdueDate);
                });

        // 4. Log interaction on lead and push follow-up date forward
        ResponseEntity<CrmDtos.InteractionDto> interactionResp = client.post()
                .uri("/api/v1/crm/interactions")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CrmDtos.CreateInteractionRequest(
                        lead.id(),
                        null,
                        InteractionType.CALL,
                        LocalDate.now(),
                        "Discussed wholesale credit terms and freight",
                        "Asked for customer onboarding",
                        upcomingDate))
                .retrieve()
                .toEntity(CrmDtos.InteractionDto.class);
        assertThat(interactionResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(interactionResp.getBody().leadId()).isEqualTo(lead.id());

        // 5. Verify follow-up date updated and no longer overdue
        ResponseEntity<List<CrmDtos.FollowUpDto>> upcomingResp = client.get()
                .uri("/api/v1/crm/follow-ups")
                .header("Authorization", "Bearer " + tokenA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(upcomingResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(upcomingResp.getBody())
                .anySatisfy(f -> {
                    assertThat(f.targetId()).isEqualTo(lead.id());
                    assertThat(f.overdue()).isFalse();
                    assertThat(f.followUpDate()).isEqualTo(upcomingDate);
                });

        // 6. Convert lead to Customer
        ResponseEntity<CrmDtos.LeadDto> convertResp = client.post()
                .uri("/api/v1/crm/leads/" + lead.id() + "/convert")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CrmDtos.ConvertLeadRequest(
                        "CUST-METRO-01",
                        CustomerCategory.WHOLESALE,
                        new BigDecimal("250000.00"),
                        15))
                .retrieve()
                .toEntity(CrmDtos.LeadDto.class);
        assertThat(convertResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        CrmDtos.LeadDto convertedLead = convertResp.getBody();
        assertThat(convertedLead).isNotNull();
        assertThat(convertedLead.stage()).isEqualTo(LeadStage.WON);
        assertThat(convertedLead.convertedCustomerId()).isNotNull();
        assertThat(convertedLead.convertedCustomerCode()).isEqualTo("CUST-METRO-01");

        UUID customerId = convertedLead.convertedCustomerId();

        // 7. Customer 360 includes converted customer details and migrated interaction
        ResponseEntity<CrmDtos.Customer360Dto> c360Resp = client.get()
                .uri("/api/v1/crm/customers/" + customerId + "/360")
                .header("Authorization", "Bearer " + tokenA)
                .retrieve()
                .toEntity(CrmDtos.Customer360Dto.class);
        assertThat(c360Resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        CrmDtos.Customer360Dto c360 = c360Resp.getBody();
        assertThat(c360).isNotNull();
        assertThat(c360.customerCode()).isEqualTo("CUST-METRO-01");
        assertThat(c360.category()).isEqualTo(CustomerCategory.WHOLESALE);
        assertThat(c360.creditLimit()).isEqualByComparingTo("250000.00");
        assertThat(c360.interactions())
                .anySatisfy(i -> assertThat(i.summary()).contains("wholesale credit terms"));

        // 8. Tenant B cannot see Tenant A lead or Customer 360
        ResponseEntity<CrmDtos.LeadDto> tenantBGetLead = client.get()
                .uri("/api/v1/crm/leads/" + lead.id())
                .header("Authorization", "Bearer " + tokenB)
                .retrieve()
                .toEntity(CrmDtos.LeadDto.class);
        assertThat(tenantBGetLead.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<PageResponse<CrmDtos.LeadDto>> tenantBList = client.get()
                .uri("/api/v1/crm/leads")
                .header("Authorization", "Bearer " + tokenB)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(tenantBList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(tenantBList.getBody().content()).isEmpty();

        ResponseEntity<CrmDtos.Customer360Dto> tenantB360 = client.get()
                .uri("/api/v1/crm/customers/" + customerId + "/360")
                .header("Authorization", "Bearer " + tokenB)
                .retrieve()
                .toEntity(CrmDtos.Customer360Dto.class);
        assertThat(tenantB360.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
