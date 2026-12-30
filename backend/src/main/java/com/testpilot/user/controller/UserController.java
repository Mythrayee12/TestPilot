package com.testpilot.user.controller;

import com.testpilot.common.dto.PageResponse;
import com.testpilot.security.UserPrincipal;
import com.testpilot.user.dto.UpdateUserRolesRequest;
import com.testpilot.user.dto.UpdateUserStatusRequest;
import com.testpilot.user.dto.UserDirectoryEntry;
import com.testpilot.user.dto.UserResponse;
import com.testpilot.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "User administration and profile lookup")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/directory")
    @Operation(summary = "Search enabled users for member pickers and assignee dropdowns")
    public ResponseEntity<PageResponse<UserDirectoryEntry>> directory(
            @RequestParam(required = false) String search,
            @ParameterObject @PageableDefault(size = 20, sort = "fullName", direction = Sort.Direction.ASC)
            Pageable pageable
    ) {
        PageResponse<UserResponse> users = userService.listUsers(search, true, pageable);
        List<UserDirectoryEntry> entries = users.content().stream()
                .map(u -> new UserDirectoryEntry(u.id(), u.username(), u.fullName(), u.email()))
                .toList();
        return ResponseEntity.ok(new PageResponse<>(
                entries, users.page(), users.size(), users.totalElements(),
                users.totalPages(), users.first(), users.last(), users.sort()
        ));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List users (ADMIN only)", description = "Paginated and filterable list of users.")
    public ResponseEntity<PageResponse<UserResponse>> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean enabled,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ResponseEntity.ok(userService.listUsers(search, enabled, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@projectAccess.canAccessUser(principal, #id)")
    @Operation(summary = "Get user by ID", description = "Accessible by ADMIN or the user themselves.")
    public ResponseEntity<UserResponse> getUser(@PathVariable UUID id) {
        return ResponseEntity.ok(userService.getById(id));
    }

    @PatchMapping("/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update user roles (ADMIN only)")
    public ResponseEntity<UserResponse> updateRoles(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserRolesRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(userService.updateRoles(id, request.roles(), principal.getId()));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Enable or disable user account (ADMIN only)")
    public ResponseEntity<UserResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(userService.updateStatus(id, request.enabled(), principal.getId()));
    }
}
