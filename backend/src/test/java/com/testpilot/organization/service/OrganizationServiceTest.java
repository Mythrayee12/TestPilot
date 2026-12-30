package com.testpilot.organization.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.testpilot.common.exception.ConflictException;
import com.testpilot.organization.dto.OrganizationDtos.CreateOrganizationRequest;
import com.testpilot.organization.dto.OrganizationDtos.OrganizationResponse;
import com.testpilot.organization.entity.Organization;
import com.testpilot.organization.entity.OrganizationStatus;
import com.testpilot.organization.repository.OrganizationRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private JdbcTemplate jdbcTemplate;

    private OrganizationService service;

    @BeforeEach
    void setUp() {
        service = new OrganizationService(organizationRepository, jdbcTemplate);
    }

    @Test
    void createsOrganizationWithNormalizedSlug() {
        when(organizationRepository.existsBySlug("acme-qa")).thenReturn(false);
        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any())).thenReturn(0L);

        OrganizationResponse res = service.create(new CreateOrganizationRequest("Acme QA", "acme-qa"));

        assertThat(res.name()).isEqualTo("Acme QA");
        assertThat(res.slug()).isEqualTo("acme-qa");
        assertThat(res.status()).isEqualTo(OrganizationStatus.ACTIVE);
    }

    @Test
    void rejectsDuplicateSlug() {
        when(organizationRepository.existsBySlug("acme-qa")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateOrganizationRequest("Acme QA", "acme-qa")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("acme-qa");
    }

    @Test
    void updatesOrganizationStatus() {
        UUID id = UUID.randomUUID();
        Organization org = new Organization("Acme QA", "acme-qa");
        when(organizationRepository.findById(id)).thenReturn(Optional.of(org));
        when(organizationRepository.save(org)).thenReturn(org);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any())).thenReturn(3L);

        OrganizationResponse res = service.updateStatus(id, OrganizationStatus.SUSPENDED);

        assertThat(res.status()).isEqualTo(OrganizationStatus.SUSPENDED);
        assertThat(res.userCount()).isEqualTo(3L);
    }
}
