package com.testpilot.common.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.UUID;

public final class BulkDeleteDtos {

    private BulkDeleteDtos() {
    }

    public record BulkDeleteRequest(
            @NotEmpty(message = "At least one id is required")
            List<UUID> ids
    ) {
    }

    public record BulkDeleteResponse(
            int deletedCount,
            int skippedCount,
            List<String> skippedReasons
    ) {
    }
}
