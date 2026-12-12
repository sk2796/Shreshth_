package com.shreshth.erp.auth;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantContext;
import com.shreshth.erp.tenant.TenantRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final SecurityProperties securityProperties;
    private final LoginRateLimiter loginRateLimiter;
    private final AuditService auditService;

    public AuthService(
            TenantRepository tenantRepository,
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtProperties jwtProperties,
            SecurityProperties securityProperties,
            LoginRateLimiter loginRateLimiter,
            AuditService auditService
    ) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.securityProperties = securityProperties;
        this.loginRateLimiter = loginRateLimiter;
        this.auditService = auditService;
    }

    @Transactional(noRollbackFor = {
            DomainException.UnauthorizedException.class,
            DomainException.AccountLockedException.class
    })
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request, String clientIp) {
        String normalizedTenant = request.tenantCode().trim().toLowerCase();
        String normalizedUser = request.username().trim().toLowerCase();
        String rateKey = clientIp + ":" + normalizedTenant + ":" + normalizedUser;
        loginRateLimiter.checkAndRecordAttempt(rateKey);

        Tenant tenant = tenantRepository.findByCodeIgnoreCase(normalizedTenant)
                .filter(Tenant::isActive)
                .orElseThrow(() -> new DomainException.UnauthorizedException("Invalid credentials"));

        User user = userRepository.findByTenantIdAndUsernameIgnoreCase(tenant.getId(), normalizedUser)
                .orElseThrow(() -> new DomainException.UnauthorizedException("Invalid credentials"));

        if (!user.isActive()) {
            throw new DomainException.UnauthorizedException("User account is disabled");
        }

        Instant now = Instant.now();
        if (user.isLockedAt(now)) {
            throw new DomainException.AccountLockedException(
                    "Account is temporarily locked until " + user.getLockedUntil());
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            handleFailedLogin(tenant, user, now);
            throw new DomainException.UnauthorizedException("Invalid credentials");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);
        loginRateLimiter.reset(rateKey);

        auditService.recordForTenant(
                tenant.getId(),
                user.getUsername(),
                "User",
                user.getId().toString(),
                AuditAction.LOGIN_SUCCESS,
                null,
                null,
                "Successful login"
        );

        return issueTokens(user, tenant);
    }

    @Transactional(noRollbackFor = DomainException.UnauthorizedException.class)
    public AuthDtos.AuthResponse refresh(AuthDtos.RefreshRequest request) {
        String hash = sha256(request.refreshToken());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new DomainException.UnauthorizedException("Invalid refresh token"));

        Instant now = Instant.now();
        if (existing.isRevoked()) {
            // Replay detection: revoke all active tokens for that user
            refreshTokenRepository.revokeAllActiveForUser(existing.getTenantId(), existing.getUserId(), now);
            throw new DomainException.UnauthorizedException("Refresh token was already used or revoked");
        }
        if (existing.isExpired(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw new DomainException.UnauthorizedException("Refresh token expired");
        }

        Tenant tenant = tenantRepository.findById(existing.getTenantId())
                .filter(Tenant::isActive)
                .orElseThrow(() -> new DomainException.UnauthorizedException("Tenant inactive or missing"));

        TenantContext.setTenantId(tenant.getId());
        try {
            User user = userRepository.findById(existing.getUserId())
                    .filter(User::isActive)
                    .orElseThrow(() -> new DomainException.UnauthorizedException("User inactive or missing"));

            String newRawRefresh = generateOpaqueToken();
            String newHash = sha256(newRawRefresh);

            existing.setRevokedAt(now);
            existing.setReplacedByHash(newHash);
            refreshTokenRepository.save(existing);

            saveRefreshToken(user, newHash, now);

            String accessToken = jwtService.generateAccessToken(user, tenant.getCode());
            return new AuthDtos.AuthResponse(
                    accessToken,
                    newRawRefresh,
                    jwtProperties.accessExpirySeconds(),
                    toSummary(user, tenant)
            );
        } finally {
            TenantContext.clear();
        }
    }

    @Transactional
    public void logout(AuthDtos.LogoutRequest request) {
        String hash = sha256(request.refreshToken());
        refreshTokenRepository.findByTokenHash(hash).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.setRevokedAt(Instant.now());
                refreshTokenRepository.save(token);
            }
        });
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserSummary currentUser(String username) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));
        User user = userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("User not found"));
        return toSummary(user, tenant);
    }

    private void handleFailedLogin(Tenant tenant, User user, Instant now) {
        int attempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(attempts);
        int maxFailed = securityProperties.lockout().maxFailedAttempts();
        if (attempts >= maxFailed) {
            Instant lockedUntil = now.plus(securityProperties.lockout().durationMinutes(), ChronoUnit.MINUTES);
            user.setLockedUntil(lockedUntil);
            userRepository.save(user);
            auditService.recordForTenant(
                    tenant.getId(),
                    user.getUsername(),
                    "User",
                    user.getId().toString(),
                    AuditAction.ACCOUNT_LOCKED,
                    null,
                    null,
                    "Account locked after " + attempts + " failed login attempts"
            );
        } else {
            userRepository.save(user);
            auditService.recordForTenant(
                    tenant.getId(),
                    user.getUsername(),
                    "User",
                    user.getId().toString(),
                    AuditAction.LOGIN_FAILURE,
                    null,
                    null,
                    "Failed login attempt " + attempts + "/" + maxFailed
            );
        }
    }

    private AuthDtos.AuthResponse issueTokens(User user, Tenant tenant) {
        String accessToken = jwtService.generateAccessToken(user, tenant.getCode());
        String rawRefresh = generateOpaqueToken();
        saveRefreshToken(user, sha256(rawRefresh), Instant.now());
        return new AuthDtos.AuthResponse(
                accessToken,
                rawRefresh,
                jwtProperties.accessExpirySeconds(),
                toSummary(user, tenant)
        );
    }

    private void saveRefreshToken(User user, String tokenHash, Instant now) {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setTenantId(user.getTenantId());
        refreshToken.setUserId(user.getId());
        refreshToken.setTokenHash(tokenHash);
        refreshToken.setExpiresAt(now.plusSeconds(jwtProperties.refreshExpirySeconds()));
        refreshTokenRepository.save(refreshToken);
    }

    private static AuthDtos.UserSummary toSummary(User user, Tenant tenant) {
        return new AuthDtos.UserSummary(
                user.getId(),
                tenant.getId(),
                tenant.getCode(),
                tenant.getName(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.isActive()
        );
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
