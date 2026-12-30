package com.testpilot.project.security;

import com.testpilot.project.entity.ProjectRole;
import com.testpilot.project.repository.ProjectMemberRepository;
import com.testpilot.security.ProjectAccessEvaluator;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Wires real {@code project_members} checks into {@link ProjectAccessEvaluator}.
 */
@Component
public class JpaProjectMembershipLookup implements ProjectAccessEvaluator.ProjectMembershipLookup {

    private static final Set<ProjectRole> MANAGER_ROLES = Set.of(ProjectRole.OWNER, ProjectRole.QA_LEAD);

    private final ProjectMemberRepository projectMemberRepository;

    public JpaProjectMembershipLookup(ProjectMemberRepository projectMemberRepository) {
        this.projectMemberRepository = projectMemberRepository;
    }

    @Override
    public boolean isMember(UUID projectId, UUID userId) {
        return projectMemberRepository.existsByProjectIdAndUserId(projectId, userId);
    }

    @Override
    public boolean isOwnerOrLead(UUID projectId, UUID userId) {
        return projectMemberRepository.existsByProjectIdAndUserIdAndProjectRoleIn(projectId, userId, MANAGER_ROLES);
    }
}
