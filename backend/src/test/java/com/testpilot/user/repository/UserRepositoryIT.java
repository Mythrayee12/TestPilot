package com.testpilot.user.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.testpilot.config.JpaConfig;
import com.testpilot.support.PostgresIntegrationTestBase;
import com.testpilot.user.entity.Role;
import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(JpaConfig.class)
class UserRepositoryIT extends PostgresIntegrationTestBase {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void flywaySeedsAllRequiredRoles() {
        List<RoleName> names = roleRepository.findAll().stream()
                .map(Role::getName)
                .toList();

        assertThat(names).containsExactlyInAnyOrder(RoleName.ADMIN, RoleName.QA_ENGINEER, RoleName.DEVELOPER);
    }

    @Test
    void enforcesCaseInsensitiveUniqueEmail() {
        Role qaRole = roleRepository.findByName(RoleName.QA_ENGINEER).orElseThrow();
        User first = new User("case@testpilot.local", "userone", "hash", "User One");
        first.replaceRoles(Set.of(qaRole));
        userRepository.saveAndFlush(first);

        User duplicate = new User("CASE@TESTPILOT.LOCAL", "usertwo", "hash", "User Two");
        duplicate.replaceRoles(Set.of(qaRole));

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void twoStepPaginationFiltersAndLoadsRoles() {
        Role devRole = roleRepository.findByName(RoleName.DEVELOPER).orElseThrow();
        User alice = new User("repo-alice@testpilot.local", "repo_alice", "hash", "Alice Dev");
        alice.replaceRoles(Set.of(devRole));
        userRepository.saveAndFlush(alice);

        Page<UUID> ids = userRepository.findIdsByFilter(
                "repo-alice",
                true,
                PageRequest.of(0, 10, Sort.by("username").ascending())
        );

        assertThat(ids.getTotalElements()).isEqualTo(1);
        List<User> loaded = userRepository.findAllWithRolesByIdIn(ids.getContent());
        assertThat(loaded).hasSize(1);
        assertThat(loaded.getFirst().getRoles()).extracting(Role::getName).containsExactly(RoleName.DEVELOPER);
    }
}
