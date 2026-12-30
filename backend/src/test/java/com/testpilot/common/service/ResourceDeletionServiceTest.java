package com.testpilot.common.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.dto.BulkDeleteDtos.BulkDeleteResponse;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.security.UserPrincipal;
import com.testpilot.user.entity.RoleName;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class ResourceDeletionServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private AuditService auditService;

    private ResourceDeletionService service;
    private UUID projectId;
    private UserPrincipal actor;

    @BeforeEach
    void setUp() {
        service = new ResourceDeletionService(jdbcTemplate, auditService);
        projectId = UUID.randomUUID();
        actor = new UserPrincipal(UUID.randomUUID(), "qa@testpilot.local", "qa", "pw", true, Set.of(RoleName.QA_ENGINEER));
    }

    @Test
    void deletesUnexecutedTestCaseAndAudits() {
        UUID caseId = UUID.randomUUID();
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq(caseId), eq(projectId)))
                .thenReturn(List.of("PAY-TC-010"));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(caseId))).thenReturn(0);

        service.deleteTestCase(projectId, caseId, actor);

        verify(jdbcTemplate).update("DELETE FROM test_suite_cases WHERE test_case_id = ?", caseId);
        verify(jdbcTemplate).update("DELETE FROM test_cases WHERE id = ? AND project_id = ?", caseId, projectId);
        verify(auditService).record(eq(projectId), eq(actor.getId()), eq("TEST_CASE_DELETED"), eq("TEST_CASE"), eq(caseId.toString()), any());
    }

    @Test
    void blocksDeletingTestCaseWithExecutions() {
        UUID caseId = UUID.randomUUID();
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq(caseId), eq(projectId)))
                .thenReturn(List.of("PAY-TC-003"));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(caseId))).thenReturn(4);

        assertThatThrownBy(() -> service.deleteTestCase(projectId, caseId, actor))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("execution record");
    }

    @Test
    void bulkDeleteTestCasesSkipsExecutedAndDeletesRest() {
        UUID okId = UUID.randomUUID();
        UUID blockedId = UUID.randomUUID();

        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq(okId), eq(projectId)))
                .thenReturn(List.of("PAY-TC-011"));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(okId))).thenReturn(0);

        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq(blockedId), eq(projectId)))
                .thenReturn(List.of("PAY-TC-003"));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(blockedId))).thenReturn(2);

        BulkDeleteResponse res = service.bulkDeleteTestCases(projectId, List.of(okId, blockedId), actor);

        assertThat(res.deletedCount()).isEqualTo(1);
        assertThat(res.skippedCount()).isEqualTo(1);
        assertThat(res.skippedReasons()).hasSize(1);
    }

    @Test
    void deletesDefectCleanly() {
        UUID defectId = UUID.randomUUID();
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq(defectId), eq(projectId)))
                .thenReturn(List.of("PAY-DEF-001"));

        service.deleteDefect(projectId, defectId, actor);

        verify(jdbcTemplate).update("DELETE FROM defects WHERE id = ? AND project_id = ?", defectId, projectId);
        verify(auditService).record(eq(projectId), eq(actor.getId()), eq("DEFECT_DELETED"), eq("DEFECT"), eq(defectId.toString()), any());
    }
}
