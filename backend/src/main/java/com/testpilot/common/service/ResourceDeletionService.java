package com.testpilot.common.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.dto.BulkDeleteDtos.BulkDeleteResponse;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.security.UserPrincipal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResourceDeletionService {

    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;

    public ResourceDeletionService(JdbcTemplate jdbcTemplate, AuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
    }

    @Transactional
    public void deleteTestCase(UUID projectId, UUID testCaseId, UserPrincipal actor) {
        List<String> keys = jdbcTemplate.queryForList(
                "SELECT case_key FROM test_cases WHERE id = ? AND project_id = ?",
                String.class,
                testCaseId,
                projectId
        );
        if (keys.isEmpty()) {
            throw new ResourceNotFoundException("Test case not found: " + testCaseId);
        }
        String caseKey = keys.get(0);

        Integer execCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM test_executions WHERE test_case_id = ?",
                Integer.class,
                testCaseId
        );
        if (execCount != null && execCount > 0) {
            throw new BusinessRuleException(
                    "Cannot delete " + caseKey + " because it has " + execCount + " execution record(s). Archive it instead."
            );
        }

        jdbcTemplate.update("DELETE FROM test_suite_cases WHERE test_case_id = ?", testCaseId);
        jdbcTemplate.update("DELETE FROM attachments WHERE entity_type = 'TEST_CASE' AND entity_id = ?", testCaseId);
        jdbcTemplate.update("DELETE FROM test_cases WHERE id = ? AND project_id = ?", testCaseId, projectId);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("caseKey", caseKey);
        auditService.record(projectId, actor.getId(), "TEST_CASE_DELETED", "TEST_CASE", testCaseId.toString(), details);
    }

    @Transactional
    public BulkDeleteResponse bulkDeleteTestCases(UUID projectId, List<UUID> ids, UserPrincipal actor) {
        int deleted = 0;
        List<String> skipped = new ArrayList<>();
        for (UUID id : ids.stream().distinct().toList()) {
            try {
                deleteTestCase(projectId, id, actor);
                deleted++;
            } catch (BusinessRuleException | ResourceNotFoundException ex) {
                skipped.add(ex.getMessage());
            }
        }
        return new BulkDeleteResponse(deleted, skipped.size(), skipped);
    }

    @Transactional
    public void deleteTestSuite(UUID projectId, UUID suiteId, UserPrincipal actor) {
        List<String> names = jdbcTemplate.queryForList(
                "SELECT name FROM test_suites WHERE id = ? AND project_id = ?",
                String.class,
                suiteId,
                projectId
        );
        if (names.isEmpty()) {
            throw new ResourceNotFoundException("Test suite not found: " + suiteId);
        }
        String name = names.get(0);

        Integer cycleCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM test_cycle_suites WHERE suite_id = ?",
                Integer.class,
                suiteId
        );
        if (cycleCount != null && cycleCount > 0) {
            throw new BusinessRuleException(
                    "Cannot delete suite '" + name + "' because it is linked to " + cycleCount + " test cycle(s). Archive it instead."
            );
        }

        jdbcTemplate.update("DELETE FROM test_suite_cases WHERE suite_id = ?", suiteId);
        jdbcTemplate.update("DELETE FROM test_suites WHERE id = ? AND project_id = ?", suiteId, projectId);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name", name);
        auditService.record(projectId, actor.getId(), "TEST_SUITE_DELETED", "TEST_SUITE", suiteId.toString(), details);
    }

    @Transactional
    public BulkDeleteResponse bulkDeleteTestSuites(UUID projectId, List<UUID> ids, UserPrincipal actor) {
        int deleted = 0;
        List<String> skipped = new ArrayList<>();
        for (UUID id : ids.stream().distinct().toList()) {
            try {
                deleteTestSuite(projectId, id, actor);
                deleted++;
            } catch (BusinessRuleException | ResourceNotFoundException ex) {
                skipped.add(ex.getMessage());
            }
        }
        return new BulkDeleteResponse(deleted, skipped.size(), skipped);
    }

    @Transactional
    public void deleteDefect(UUID projectId, UUID defectId, UserPrincipal actor) {
        List<String> keys = jdbcTemplate.queryForList(
                "SELECT defect_key FROM defects WHERE id = ? AND project_id = ?",
                String.class,
                defectId,
                projectId
        );
        if (keys.isEmpty()) {
            throw new ResourceNotFoundException("Defect not found: " + defectId);
        }
        String defectKey = keys.get(0);

        jdbcTemplate.update("DELETE FROM attachments WHERE entity_type = 'DEFECT' AND entity_id = ?", defectId);
        jdbcTemplate.update("DELETE FROM defects WHERE id = ? AND project_id = ?", defectId, projectId);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("defectKey", defectKey);
        auditService.record(projectId, actor.getId(), "DEFECT_DELETED", "DEFECT", defectId.toString(), details);
    }

    @Transactional
    public BulkDeleteResponse bulkDeleteDefects(UUID projectId, List<UUID> ids, UserPrincipal actor) {
        int deleted = 0;
        List<String> skipped = new ArrayList<>();
        for (UUID id : ids.stream().distinct().toList()) {
            try {
                deleteDefect(projectId, id, actor);
                deleted++;
            } catch (BusinessRuleException | ResourceNotFoundException ex) {
                skipped.add(ex.getMessage());
            }
        }
        return new BulkDeleteResponse(deleted, skipped.size(), skipped);
    }
}
