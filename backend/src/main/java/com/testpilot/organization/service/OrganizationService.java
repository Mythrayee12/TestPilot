package com.testpilot.organization.service;

import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.organization.dto.OrganizationDtos.CreateOrganizationRequest;
import com.testpilot.organization.dto.OrganizationDtos.OrganizationResponse;
import com.testpilot.organization.entity.Organization;
import com.testpilot.organization.entity.OrganizationStatus;
import com.testpilot.organization.repository.OrganizationRepository;
import com.testpilot.security.UserPrincipal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationService {

    public static final UUID DEFAULT_ORG_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final OrganizationRepository organizationRepository;
    private final JdbcTemplate jdbcTemplate;

    public OrganizationService(OrganizationRepository organizationRepository, JdbcTemplate jdbcTemplate) {
        this.organizationRepository = organizationRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public OrganizationResponse getCurrentOrganization(UserPrincipal actor) {
        UUID orgId = jdbcTemplate.queryForObject(
                "SELECT organization_id FROM users WHERE id = ?",
                UUID.class,
                actor.getId()
        );
        Organization org = organizationRepository.findById(orgId != null ? orgId : DEFAULT_ORG_ID)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        return toResponse(org);
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> listAll() {
        return organizationRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public OrganizationResponse create(CreateOrganizationRequest request) {
        String normalizedSlug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (organizationRepository.existsBySlug(normalizedSlug)) {
            throw new ConflictException("An organization with slug '" + normalizedSlug + "' already exists");
        }
        Organization saved = organizationRepository.save(new Organization(request.name().trim(), normalizedSlug));
        return toResponse(saved);
    }

    @Transactional
    public OrganizationResponse updateStatus(UUID id, OrganizationStatus status) {
        Organization org = organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found: " + id));
        org.setStatus(status);
        return toResponse(organizationRepository.save(org));
    }

    private OrganizationResponse toResponse(Organization org) {
        Long users = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE organization_id = ?",
                Long.class,
                org.getId()
        );
        Long projects = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM projects WHERE organization_id = ?",
                Long.class,
                org.getId()
        );
        return new OrganizationResponse(
                org.getId(),
                org.getName(),
                org.getSlug(),
                org.getStatus(),
                users == null ? 0 : users,
                projects == null ? 0 : projects,
                org.getCreatedAt(),
                org.getUpdatedAt()
        );
    }
}
