package com.testpilot.user.dto;

import java.util.UUID;

/**
 * Minimal user reference returned to authenticated users for member pickers and assignee dropdowns.
 */
public record UserDirectoryEntry(
        UUID id,
        String username,
        String fullName,
        String email
) {
}
