package com.testpilot.generator.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.UUID;

public final class WorkflowGeneratorDtos {

    private WorkflowGeneratorDtos() {
    }

    public record GenerateFromOpenApiRequest(
            @NotBlank(message = "OpenAPI JSON specification is required")
            String openApiJson,
            Boolean includeNegativeCases,
            @Min(1) @Max(50)
            Integer maxEndpoints
    ) {
    }

    public record GeneratedTestCaseSummary(
            UUID id,
            String caseKey,
            String title,
            String method,
            String path,
            String category
    ) {
    }

    public record GenerateWorkflowsResponse(
            int totalEndpointsScanned,
            int createdCount,
            List<GeneratedTestCaseSummary> created
    ) {
    }

    public record DiscoveredForm(
            String name,
            List<String> fields
    ) {
    }

    public record DiscoveredPage(
            @NotBlank(message = "Page URL is required")
            String url,
            String title,
            List<DiscoveredForm> forms,
            List<String> buttons
    ) {
    }

    public record GenerateFromDiscoveryRequest(
            List<DiscoveredPage> pages,
            Boolean includeNegativeCases,
            @Min(1) @Max(50)
            Integer maxPages
    ) {
    }
}
