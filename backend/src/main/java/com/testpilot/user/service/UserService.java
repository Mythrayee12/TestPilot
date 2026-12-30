package com.testpilot.user.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.dto.PageResponse;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.user.dto.UserResponse;
import com.testpilot.user.entity.Role;
import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import com.testpilot.user.mapper.UserMapper;
import com.testpilot.user.repository.RefreshTokenRepository;
import com.testpilot.user.repository.RoleRepository;
import com.testpilot.user.repository.UserRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(String search, Boolean enabled, Pageable pageable) {
        Page<UUID> idPage = userRepository.findIdsByFilter(
                search == null ? null : search.trim(),
                enabled,
                pageable
        );
        if (idPage.isEmpty()) {
            return PageResponse.from(Page.empty(pageable));
        }

        // Preserve page order after batch-fetching users with their roles (no N+1, no in-memory paging).
        Map<UUID, User> usersById = userRepository.findAllWithRolesByIdIn(idPage.getContent()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        List<UserResponse> ordered = idPage.getContent().stream()
                .map(usersById::get)
                .map(UserMapper::toResponse)
                .toList();

        return PageResponse.from(new PageImpl<>(ordered, pageable, idPage.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public UserResponse getById(UUID userId) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        return UserMapper.toResponse(user);
    }

    @Transactional
    public UserResponse updateRoles(UUID targetUserId, Set<RoleName> newRoleNames, UUID actorId) {
        User user = userRepository.findByIdWithRoles(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + targetUserId));

        boolean currentlyAdmin = user.hasRole(RoleName.ADMIN);
        boolean willRemainAdmin = newRoleNames.contains(RoleName.ADMIN);
        if (currentlyAdmin && !willRemainAdmin && userRepository.countByRoleName(RoleName.ADMIN) <= 1) {
            throw new BusinessRuleException("Cannot remove ADMIN role from the last remaining administrator");
        }

        Set<Role> resolvedRoles = roleRepository.findByNameIn(newRoleNames);
        if (resolvedRoles.size() != newRoleNames.size()) {
            throw new ResourceNotFoundException("One or more requested roles do not exist");
        }

        List<String> previousRoles = user.getRoles().stream().map(r -> r.getName().name()).sorted().toList();
        user.replaceRoles(resolvedRoles);
        User saved = userRepository.save(user);

        Map<String, Object> details = new HashMap<>();
        details.put("previousRoles", previousRoles);
        details.put("newRoles", newRoleNames.stream().map(Enum::name).sorted().toList());
        auditService.record(null, actorId, "USER_ROLES_UPDATED", "USER", saved.getId().toString(), details);

        return UserMapper.toResponse(saved);
    }

    @Transactional
    public UserResponse updateStatus(UUID targetUserId, boolean enabled, UUID actorId) {
        User user = userRepository.findByIdWithRoles(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + targetUserId));

        if (!enabled && targetUserId.equals(actorId)) {
            throw new BusinessRuleException("Administrators cannot disable their own account");
        }
        if (!enabled && user.hasRole(RoleName.ADMIN) && userRepository.countByRoleName(RoleName.ADMIN) <= 1) {
            throw new BusinessRuleException("Cannot disable the last remaining administrator");
        }

        user.setEnabled(enabled);
        User saved = userRepository.save(user);

        if (!enabled) {
            refreshTokenRepository.revokeAllActiveByUserId(saved.getId(), Instant.now());
        }

        auditService.record(
                null,
                actorId,
                enabled ? "USER_ENABLED" : "USER_DISABLED",
                "USER",
                saved.getId().toString(),
                Map.of("enabled", enabled)
        );

        return UserMapper.toResponse(saved);
    }
}
