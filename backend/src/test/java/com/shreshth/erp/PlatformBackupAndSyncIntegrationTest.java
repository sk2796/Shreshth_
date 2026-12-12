package com.shreshth.erp;

import com.shreshth.erp.auth.AuthDtos;
import com.shreshth.erp.auth.Role;
import com.shreshth.erp.auth.User;
import com.shreshth.erp.auth.UserRepository;
import com.shreshth.erp.platform.CloudSyncService;
import com.shreshth.erp.platform.PlatformSyncRun;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class PlatformBackupAndSyncIntegrationTest {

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

        if (tenantRepository.findByCodeIgnoreCase("PLAT_A").isEmpty()) {
            Tenant a = new Tenant();
            a.setCode("PLAT_A");
            a.setName("Platform Test Mill");
            a = tenantRepository.save(a);
            createUser(a.getId(), "plat_admin", Role.ADMIN, passwordEncoder.encode("StrongPass@123"));
            createUser(a.getId(), "plat_viewer", Role.VIEWER, passwordEncoder.encode("StrongPass@123"));
        }
    }

    private void createUser(UUID tenantId, String username, Role role, String hash) {
        User u = new User();
        u.setTenantId(tenantId);
        u.setUsername(username);
        u.setEmail(username + "@plat.local");
        u.setFullName(username);
        u.setPasswordHash(hash);
        u.setRole(role);
        u.setActive(true);
        userRepository.save(u);
    }

    private String login(String username) {
        ResponseEntity<AuthDtos.AuthResponse> resp = client.post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AuthDtos.LoginRequest("PLAT_A", username, "StrongPass@123"))
                .retrieve()
                .toEntity(AuthDtos.AuthResponse.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        return resp.getBody().accessToken();
    }

    @Test
    void verifiesOfflineSyncStatusAndAdminOnlyPlatformEndpoints() {
        String adminToken = login("plat_admin");
        String viewerToken = login("plat_viewer");

        // Non-admin is forbidden
        ResponseEntity<String> viewerResp = client.get()
                .uri("/api/v1/platform/backups")
                .header("Authorization", "Bearer " + viewerToken)
                .retrieve()
                .toEntity(String.class);
        assertThat(viewerResp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Sync status works in offline/unconfigured mode
        ResponseEntity<CloudSyncService.SyncStatusDto> statusResp = client.get()
                .uri("/api/v1/platform/sync/status")
                .header("Authorization", "Bearer " + adminToken)
                .retrieve()
                .toEntity(CloudSyncService.SyncStatusDto.class);
        assertThat(statusResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(statusResp.getBody()).isNotNull();
        assertThat(statusResp.getBody().online()).isFalse();

        // Trigger sync records SKIPPED without blocking
        ResponseEntity<PlatformSyncRun> syncResp = client.post()
                .uri("/api/v1/platform/sync/now")
                .header("Authorization", "Bearer " + adminToken)
                .retrieve()
                .toEntity(PlatformSyncRun.class);
        assertThat(syncResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(syncResp.getBody().getStatus()).isEqualTo("SKIPPED");

        // List backups returns 200 OK
        ResponseEntity<List> backupsResp = client.get()
                .uri("/api/v1/platform/backups")
                .header("Authorization", "Bearer " + adminToken)
                .retrieve()
                .toEntity(List.class);
        assertThat(backupsResp.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
