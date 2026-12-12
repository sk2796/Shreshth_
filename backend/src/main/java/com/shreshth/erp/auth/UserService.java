package com.shreshth.erp.auth;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuthDtos.UserDto> list(String search, Role role, Pageable pageable) {
        Specification<User> spec = Specification.where((root, _, cb) -> cb.conjunction());
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, _, cb) -> cb.or(
                    cb.like(cb.lower(root.get("username")), like),
                    cb.like(cb.lower(root.get("fullName")), like),
                    cb.like(cb.lower(root.get("email")), like)
            ));
        }
        if (role != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("role"), role));
        }
        return PageResponse.from(userRepository.findAll(spec, pageable).map(UserService::toDto));
    }

    @Transactional
    public AuthDtos.UserDto create(AuthDtos.CreateUserRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String username = request.username().trim().toLowerCase();
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByTenantIdAndUsernameIgnoreCase(tenantId, username)) {
            throw new DomainException.DuplicateResourceException("Username already exists: " + username);
        }
        if (userRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, email)) {
            throw new DomainException.DuplicateResourceException("Email already exists: " + email);
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);

        User saved = userRepository.save(user);
        AuthDtos.UserDto dto = toDto(saved);
        auditService.record("User", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created user " + saved.getUsername());
        return dto;
    }

    @Transactional
    public AuthDtos.UserDto update(UUID id, AuthDtos.UpdateUserRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("User not found"));

        AuthDtos.UserDto oldDto = toDto(user);
        Role previousRole = user.getRole();
        user.setEmail(request.email().trim().toLowerCase());
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setActive(request.active());

        if (!request.active()) {
            refreshTokenRepository.revokeAllActiveForUser(user.getTenantId(), user.getId(), Instant.now());
        }

        User saved = userRepository.save(user);
        AuthDtos.UserDto newDto = toDto(saved);
        AuditAction action = previousRole != saved.getRole() ? AuditAction.ROLE_CHANGE : AuditAction.UPDATE;
        auditService.record("User", saved.getId().toString(), action, oldDto, newDto,
                "Updated user " + saved.getUsername());
        return newDto;
    }

    @Transactional
    public void resetPassword(UUID id, AuthDtos.ResetPasswordRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("User not found"));
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveForUser(user.getTenantId(), user.getId(), Instant.now());
        auditService.record("User", user.getId().toString(), AuditAction.UPDATE, null, null,
                "Reset password for user " + user.getUsername());
    }

    @Transactional
    public AuthDtos.UserDto unlock(UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("User not found"));
        AuthDtos.UserDto oldDto = toDto(user);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        User saved = userRepository.save(user);
        AuthDtos.UserDto newDto = toDto(saved);
        auditService.record("User", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, newDto,
                "Unlocked user " + saved.getUsername());
        return newDto;
    }

    private static AuthDtos.UserDto toDto(User u) {
        return new AuthDtos.UserDto(
                u.getId(),
                u.getUsername(),
                u.getEmail(),
                u.getFullName(),
                u.getRole(),
                u.isActive(),
                u.getFailedLoginAttempts(),
                u.getLockedUntil(),
                u.getCreatedAt(),
                u.getUpdatedAt()
        );
    }
}
