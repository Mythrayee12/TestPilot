package com.testpilot.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.user.dto.UserResponse;
import com.testpilot.user.entity.Role;
import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.RefreshTokenRepository;
import com.testpilot.user.repository.RoleRepository;
import com.testpilot.user.repository.UserRepository;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private UserService userService;

    @Test
    void updateRoles_blocksRemovingLastAdmin() {
        UUID adminId = UUID.randomUUID();
        User admin = withId(new User("admin@test.local", "admin", "hash", "Admin"), adminId);
        admin.replaceRoles(Set.of(new Role(RoleName.ADMIN, "Admin")));

        when(userRepository.findByIdWithRoles(adminId)).thenReturn(Optional.of(admin));
        when(userRepository.countByRoleName(RoleName.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> userService.updateRoles(adminId, Set.of(RoleName.DEVELOPER), adminId))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("last remaining administrator");
    }

    @Test
    void updateStatus_blocksSelfDisable() {
        UUID adminId = UUID.randomUUID();
        User admin = withId(new User("admin@test.local", "admin", "hash", "Admin"), adminId);
        admin.replaceRoles(Set.of(new Role(RoleName.ADMIN, "Admin")));

        when(userRepository.findByIdWithRoles(adminId)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> userService.updateStatus(adminId, false, adminId))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("own account");
    }

    @Test
    void updateStatus_disableRevokesAllRefreshTokens() {
        UUID targetId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        User target = withId(new User("dev@test.local", "dev", "hash", "Dev User"), targetId);
        target.replaceRoles(Set.of(new Role(RoleName.DEVELOPER, "Dev")));

        when(userRepository.findByIdWithRoles(targetId)).thenReturn(Optional.of(target));
        when(userRepository.save(target)).thenReturn(target);

        UserResponse response = userService.updateStatus(targetId, false, adminId);

        assertThat(response.enabled()).isFalse();
        verify(refreshTokenRepository).revokeAllActiveByUserId(eq(targetId), any(Instant.class));
        verify(auditService).record(any(), eq(adminId), eq("USER_DISABLED"), eq("USER"), eq(targetId.toString()), any());
    }

    private User withId(User user, UUID id) {
        try {
            Field field = User.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(user, id);
            return user;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
