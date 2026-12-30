package com.testpilot.security;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Central project-level authorization evaluator invoked from {@code @PreAuthorize} expressions and services.
 * Phase 2 will register a {@link ProjectMembershipLookup} backed by {@code project_members}.
 */
@Component("projectAccess")
public class ProjectAccessEvaluator {

    private final Optional<ProjectMembershipLookup> membershipLookup;

    public ProjectAccessEvaluator(Optional<ProjectMembershipLookup> membershipLookup) {
        this.membershipLookup = membershipLookup;
    }

    public boolean canAccessUser(UserPrincipal principal, UUID targetUserId) {
        return principal != null && (principal.isAdmin() || principal.getId().equals(targetUserId));
    }

    public boolean canReadProject(UserPrincipal principal, UUID projectId) {
        if (principal == null) {
            return false;
        }
        if (principal.isAdmin()) {
            return true;
        }
        return membershipLookup
                .map(lookup -> lookup.isMember(projectId, principal.getId()))
                .orElse(false);
    }

    public boolean canManageProject(UserPrincipal principal, UUID projectId) {
        if (principal == null) {
            return false;
        }
        if (principal.isAdmin()) {
            return true;
        }
        return membershipLookup
                .map(lookup -> lookup.isOwnerOrLead(projectId, principal.getId()))
                .orElse(false);
    }

    public interface ProjectMembershipLookup {
        boolean isMember(UUID projectId, UUID userId);

        boolean isOwnerOrLead(UUID projectId, UUID userId);
    }
}
