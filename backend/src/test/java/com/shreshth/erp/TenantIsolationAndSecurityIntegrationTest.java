package com.shreshth.erp;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditEventDto;
import com.shreshth.erp.auth.AuthDtos;
import com.shreshth.erp.auth.Role;
import com.shreshth.erp.auth.User;
import com.shreshth.erp.auth.UserRepository;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantContext;
import com.shreshth.erp.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class TenantIsolationAndSecurityIntegrationTest {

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
    private FarmerRepository farmerRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private RestClient client;
    private UUID tenantAId;
    private UUID tenantBId;

    @BeforeEach
    void setUp() {
        client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(_ -> true, (_, _) -> {})
                .build();

        if (tenantRepository.findByCodeIgnoreCase("TENANT_A").isEmpty()) {
            Tenant a = new Tenant();
            a.setCode("TENANT_A");
            a.setName("Mill Alpha");
            a = tenantRepository.save(a);
            tenantAId = a.getId();

            Tenant b = new Tenant();
            b.setCode("TENANT_B");
            b.setName("Mill Beta");
            b = tenantRepository.save(b);
            tenantBId = b.getId();

            String hash = passwordEncoder.encode("StrongPass@123");
            createUser(tenantAId, "admin_a", "admin@a.local", Role.ADMIN, hash);
            createUser(tenantAId, "viewer_a", "viewer@a.local", Role.VIEWER, hash);
            createUser(tenantAId, "purchase_a", "purchase@a.local", Role.PURCHASE, hash);
            createUser(tenantBId, "admin_b", "admin@b.local", Role.ADMIN, hash);
        } else {
            tenantAId = tenantRepository.findByCodeIgnoreCase("TENANT_A").orElseThrow().getId();
            tenantBId = tenantRepository.findByCodeIgnoreCase("TENANT_B").orElseThrow().getId();
        }
    }

    private void createUser(UUID tenantId, String username, String email, Role role, String hash) {
        User u = new User();
        u.setTenantId(tenantId);
        u.setUsername(username);
        u.setEmail(email);
        u.setFullName(username);
        u.setPasswordHash(hash);
        u.setRole(role);
        u.setActive(true);
        userRepository.save(u);
    }

    private AuthDtos.AuthResponse login(String tenantCode, String username, String password) {
        ResponseEntity<AuthDtos.AuthResponse> resp = client.post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AuthDtos.LoginRequest(tenantCode, username, password))
                .retrieve()
                .toEntity(AuthDtos.AuthResponse.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isNotNull();
        return resp.getBody();
    }

    @Test
    void tenantACannotReadOrMutateTenantBDataAndViceVersa() {
        AuthDtos.AuthResponse authA = login("TENANT_A", "admin_a", "StrongPass@123");
        AuthDtos.AuthResponse authB = login("TENANT_B", "admin_b", "StrongPass@123");

        // Tenant A creates a farmer
        MasterDtos.FarmerRequest createFarmer = new MasterDtos.FarmerRequest(
                "FRM-A-01", "Kishan Lal", "9999000011",
                "Sehore", "Sehore", "MP", "Ward 1",
                null, null, null, new BigDecimal("1500.00"), true
        );
        ResponseEntity<MasterDtos.FarmerDto> createdResp = client.post()
                .uri("/api/v1/masters/farmers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + authA.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(createFarmer)
                .retrieve()
                .toEntity(MasterDtos.FarmerDto.class);

        assertThat(createdResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID farmerAId = createdResp.getBody().id();

        // Tenant B lists farmers -> must NOT see Tenant A's farmer
        ResponseEntity<PageResponse<MasterDtos.FarmerDto>> listBResp = client.get()
                .uri("/api/v1/masters/farmers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + authB.accessToken())
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(listBResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listBResp.getBody().content())
                .noneMatch(f -> f.id().equals(farmerAId) || f.code().equals("FRM-A-01"));

        // Tenant B tries direct GET by ID of Tenant A's farmer -> 404 (Hibernate applyToLoadByKey filter)
        ResponseEntity<String> directGetB = client.get()
                .uri("/api/v1/masters/farmers/" + farmerAId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + authB.accessToken())
                .retrieve()
                .toEntity(String.class);
        assertThat(directGetB.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // Tenant B tries PUT on Tenant A's farmer -> 404
        ResponseEntity<String> updateB = client.put()
                .uri("/api/v1/masters/farmers/" + farmerAId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + authB.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(createFarmer)
                .retrieve()
                .toEntity(String.class);
        assertThat(updateB.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // Verify Tenant B also cannot see Tenant A's audit events
        ResponseEntity<PageResponse<AuditEventDto>> auditBResp = client.get()
                .uri("/api/v1/audit-events?entityType=Farmer")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + authB.accessToken())
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(auditBResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(auditBResp.getBody().content())
                .noneMatch(e -> e.entityId().equals(farmerAId.toString()));

        // Verify direct repository check under TenantContext B also returns empty
        TenantContext.setTenantId(tenantBId);
        try {
            assertThat(farmerRepository.findById(farmerAId)).isEmpty();
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    void enforcesRbacAuditTrailAndRefreshTokenRotation() {
        AuthDtos.AuthResponse viewerAuth = login("TENANT_A", "viewer_a", "StrongPass@123");
        AuthDtos.AuthResponse purchaseAuth = login("TENANT_A", "purchase_a", "StrongPass@123");
        AuthDtos.AuthResponse adminAuth = login("TENANT_A", "admin_a", "StrongPass@123");

        MasterDtos.FarmerRequest farmerReq = new MasterDtos.FarmerRequest(
                "FRM-A-02", "Suresh Patel", "9999000022",
                "Ashta", "Sehore", "MP", null,
                null, null, null, new BigDecimal("250.50"), true
        );

        // VIEWER cannot create farmer -> 403 Forbidden
        ResponseEntity<String> viewerPost = client.post()
                .uri("/api/v1/masters/farmers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerAuth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(farmerReq)
                .retrieve()
                .toEntity(String.class);
        assertThat(viewerPost.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // PURCHASE can create farmer -> 201 Created
        ResponseEntity<MasterDtos.FarmerDto> purchasePost = client.post()
                .uri("/api/v1/masters/farmers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + purchaseAuth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(farmerReq)
                .retrieve()
                .toEntity(MasterDtos.FarmerDto.class);
        assertThat(purchasePost.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID farmerId = purchasePost.getBody().id();

        // Update farmer -> verify audit log captures old and new values
        MasterDtos.FarmerRequest updateReq = new MasterDtos.FarmerRequest(
                "FRM-A-02", "Suresh Patel Updated", "9999000022",
                "Ashta", "Sehore", "MP", null,
                null, null, null, new BigDecimal("500.00"), true
        );
        ResponseEntity<MasterDtos.FarmerDto> updated = client.put()
                .uri("/api/v1/masters/farmers/" + farmerId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + purchaseAuth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(updateReq)
                .retrieve()
                .toEntity(MasterDtos.FarmerDto.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updated.getBody().openingBalance()).isEqualByComparingTo("500.00");

        ResponseEntity<PageResponse<AuditEventDto>> auditResp = client.get()
                .uri("/api/v1/audit-events?entityType=Farmer&entityId=" + farmerId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAuth.accessToken())
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(auditResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(auditResp.getBody().content()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(auditResp.getBody().content())
                .anySatisfy(ev -> {
                    assertThat(ev.action()).isEqualTo(AuditAction.UPDATE);
                    assertThat(ev.actor()).isEqualTo("purchase_a");
                    assertThat(ev.oldValue()).contains("Suresh Patel");
                    assertThat(ev.newValue()).contains("Suresh Patel Updated");
                });

        // Refresh token rotation & replay rejection
        ResponseEntity<AuthDtos.AuthResponse> refreshed = client.post()
                .uri("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AuthDtos.RefreshRequest(viewerAuth.refreshToken()))
                .retrieve()
                .toEntity(AuthDtos.AuthResponse.class);
        assertThat(refreshed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(refreshed.getBody().refreshToken()).isNotEqualTo(viewerAuth.refreshToken());

        ResponseEntity<String> replay = client.post()
                .uri("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AuthDtos.RefreshRequest(viewerAuth.refreshToken()))
                .retrieve()
                .toEntity(String.class);
        assertThat(replay.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void locksAccountAfterRepeatedFailedLogins() {
        createUserIfMissing(tenantAId, "lock_test_user");

        for (int i = 0; i < 5; i++) {
            ResponseEntity<String> badLogin = client.post()
                    .uri("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new AuthDtos.LoginRequest("TENANT_A", "lock_test_user", "WrongPass"))
                    .retrieve()
                    .toEntity(String.class);
            assertThat(badLogin.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        // 6th attempt even with right password should return 423 Locked
        ResponseEntity<String> lockedLogin = client.post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AuthDtos.LoginRequest("TENANT_A", "lock_test_user", "StrongPass@123"))
                .retrieve()
                .toEntity(String.class);
        assertThat(lockedLogin.getStatusCode()).isEqualTo(HttpStatus.LOCKED);
    }

    private void createUserIfMissing(UUID tenantId, String username) {
        if (userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username).isEmpty()) {
            createUser(tenantId, username, username + "@a.local", Role.VIEWER, passwordEncoder.encode("StrongPass@123"));
        }
    }
}
