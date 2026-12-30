package com.testpilot.defect.entity;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Defect lifecycle states with an explicit transition matrix enforced in the service layer.
 */
public enum DefectStatus {
    OPEN,
    IN_PROGRESS,
    BLOCKED,
    RESOLVED,
    VERIFIED,
    CLOSED,
    REOPENED,
    WONT_FIX,
    DUPLICATE;

    private static final Map<DefectStatus, Set<DefectStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(DefectStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(OPEN, Set.of(IN_PROGRESS, BLOCKED, WONT_FIX, DUPLICATE));
        ALLOWED_TRANSITIONS.put(IN_PROGRESS, Set.of(RESOLVED, BLOCKED, OPEN, WONT_FIX, DUPLICATE));
        ALLOWED_TRANSITIONS.put(BLOCKED, Set.of(IN_PROGRESS, OPEN, WONT_FIX));
        ALLOWED_TRANSITIONS.put(RESOLVED, Set.of(VERIFIED, REOPENED));
        ALLOWED_TRANSITIONS.put(VERIFIED, Set.of(CLOSED, REOPENED));
        ALLOWED_TRANSITIONS.put(CLOSED, Set.of(REOPENED));
        ALLOWED_TRANSITIONS.put(REOPENED, Set.of(IN_PROGRESS, OPEN, BLOCKED, WONT_FIX, DUPLICATE));
        ALLOWED_TRANSITIONS.put(WONT_FIX, Set.of(REOPENED));
        ALLOWED_TRANSITIONS.put(DUPLICATE, Set.of(REOPENED));
    }

    public boolean canTransitionTo(DefectStatus next) {
        return ALLOWED_TRANSITIONS.getOrDefault(this, Set.of()).contains(next);
    }

    public Set<DefectStatus> allowedNextStates() {
        return ALLOWED_TRANSITIONS.getOrDefault(this, Set.of());
    }
}
