package com.shreshth.erp;

import com.shreshth.erp.analytics.AnalyticsDtos;
import com.shreshth.erp.auth.AuthDtos;
import com.shreshth.erp.auth.Role;
import com.shreshth.erp.auth.User;
import com.shreshth.erp.auth.UserRepository;
import com.shreshth.erp.importexport.BulkImportService;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class AnalyticsAndImportExportIntegrationTest {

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

        if (tenantRepository.findByCodeIgnoreCase("MIS_A").isEmpty()) {
            Tenant a = new Tenant();
            a.setCode("MIS_A");
            a.setName("MIS Test Mill");
            a = tenantRepository.save(a);
            createUser(a.getId(), "admin_a", Role.ADMIN, passwordEncoder.encode("StrongPass@123"));
        }
    }

    private void createUser(UUID tenantId, String username, Role role, String hash) {
        User u = new User();
        u.setTenantId(tenantId);
        u.setUsername(username);
        u.setEmail(username + "@mis.local");
        u.setFullName(username);
        u.setPasswordHash(hash);
        u.setRole(role);
        u.setActive(true);
        userRepository.save(u);
    }

    private String login() {
        ResponseEntity<AuthDtos.AuthResponse> resp = client.post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AuthDtos.LoginRequest("MIS_A", "admin_a", "StrongPass@123"))
                .retrieve()
                .toEntity(AuthDtos.AuthResponse.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        return resp.getBody().accessToken();
    }

    @Test
    void verifiesDashboardReportsTemplatesBulkImportAndExports() {
        String token = login();

        // 1. Dashboard & Report endpoints
        var dash = client.get()
                .uri("/api/v1/analytics/dashboard")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toEntity(AnalyticsDtos.DashboardDto.class);
        assertThat(dash.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(dash.getBody().totalStockValue()).isNotNull();

        var rpt = client.get()
                .uri("/api/v1/reports/yield-wastage")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toEntity(AnalyticsDtos.ReportTableDto.class);
        assertThat(rpt.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rpt.getBody().columns()).contains("Batch No", "Yield %");

        // 2. Template Download (xlsx)
        ResponseEntity<byte[]> tpl = client.get()
                .uri("/api/v1/import-export/templates/farmers?format=xlsx")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toEntity(byte[].class);
        assertThat(tpl.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(tpl.getBody()[0]).isEqualTo((byte) 'P');

        // 3. Mixed valid + invalid CSV import
        String csv = """
                code,name,vendor_type,phone,gstin,state,opening_balance
                FRM-IMP-1,Raju Farmer,FARMER,9826011122,,Madhya Pradesh,1500.00
                ,Missing Code Farmer,FARMER,9826011123,,Madhya Pradesh,0.00
                """;
        var parts = new LinkedMultiValueMap<String, Object>();
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.TEXT_PLAIN);
        parts.add("file", new HttpEntity<>(new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "farmers.csv";
            }
        }, fileHeaders));

        ResponseEntity<BulkImportService.ImportResultDto> imp = client.post()
                .uri("/api/v1/import-export/import/farmers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .retrieve()
                .toEntity(BulkImportService.ImportResultDto.class);
        assertThat(imp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(imp.getBody().importedCount()).isEqualTo(1);
        assertThat(imp.getBody().failedCount()).isEqualTo(1);
        assertThat(imp.getBody().errors().getFirst().rowNumber()).isEqualTo(3);

        // 4. Exports in CSV, XLSX, PDF
        ResponseEntity<byte[]> csvExp = client.get()
                .uri("/api/v1/import-export/export/farmers?format=csv")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toEntity(byte[].class);
        assertThat(csvExp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new String(csvExp.getBody(), StandardCharsets.UTF_8)).contains("FRM-IMP-1");

        ResponseEntity<byte[]> pdfExp = client.get()
                .uri("/api/v1/import-export/export/farmers?format=pdf")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toEntity(byte[].class);
        assertThat(pdfExp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new String(pdfExp.getBody(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }
}
