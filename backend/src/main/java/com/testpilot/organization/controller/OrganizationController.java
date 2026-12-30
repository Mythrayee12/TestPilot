package com.testpilot.organization.controller;

import com.testpilot.organization.dto.OrganizationDtos.CreateOrganizationRequest;
import com.testpilot.organization.dto.OrganizationDtos.OrganizationResponse;
import com.testpilot.organization.dto.OrganizationDtos.UpdateOrganizationStatusRequest;
import com.testpilot.organization.service.OrganizationService;
import com.testpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations")
@Tag(name = "Organizations", description = "Multi-tenant organization workspaces and SUPER_ADMIN tenant management")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping("/current")
    @Operation(summary = "Get the signed-in user's organization workspace")
    public ResponseEntity<OrganizationResponse> current(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(organizationService.getCurrentOrganization(principal));
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "List all tenant organizations (SUPER_ADMIN only)")
    public ResponseEntity<List<OrganizationResponse>> listAll() {
        return ResponseEntity.ok(organizationService.listAll());
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Create a new tenant organization (SUPER_ADMIN only)")
    public ResponseEntity<OrganizationResponse> create(@Valid @RequestBody CreateOrganizationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(organizationService.create(request));
    }

    @PatchMapping("/{organizationId}/status")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Activate or suspend a tenant organization (SUPER_ADMIN only)")
    public ResponseEntity<OrganizationResponse> updateStatus(
            @PathVariable UUID organizationId,
            @Valid @RequestBody UpdateOrganizationStatusRequest request
    ) {
        return ResponseEntity.ok(organizationService.updateStatus(organizationId, request.status()));
    }
}
