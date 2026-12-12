package com.shreshth.erp.auth;

import com.shreshth.erp.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Users & Roles", description = "Tenant-scoped user and RBAC management (ADMIN only)")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public PageResponse<AuthDtos.UserDto> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Role role,
            @PageableDefault(size = 20, sort = "username", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return userService.list(search, role, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.UserDto create(@Valid @RequestBody AuthDtos.CreateUserRequest request) {
        return userService.create(request);
    }

    @PutMapping("/{id}")
    public AuthDtos.UserDto update(
            @PathVariable UUID id,
            @Valid @RequestBody AuthDtos.UpdateUserRequest request
    ) {
        return userService.update(id, request);
    }

    @PostMapping("/{id}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(
            @PathVariable UUID id,
            @Valid @RequestBody AuthDtos.ResetPasswordRequest request
    ) {
        userService.resetPassword(id, request);
    }

    @PostMapping("/{id}/unlock")
    public AuthDtos.UserDto unlock(@PathVariable UUID id) {
        return userService.unlock(id);
    }
}
