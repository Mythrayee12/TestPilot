package com.testpilot.generator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.generator.config.LlmProperties;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromAiRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateWorkflowsResponse;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.dto.TestCaseDtos.CreateTestCaseRequest;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseDetailResponse;
import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.entity.TestType;
import com.testpilot.testcase.service.TestCaseService;
import com.testpilot.user.entity.RoleName;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AiWorkflowGeneratorServiceTest {

    @Mock
    private TestCaseService testCaseService;

    private UUID projectId;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        principal = new UserPrincipal(UUID.randomUUID(), "qa@testpilot.local", "qa", "pw", true, Set.of(RoleName.QA_ENGINEER));
    }

    @Test
    void rejectsWhenLlmIsNotConfigured() {
        AiWorkflowGeneratorService service = new AiWorkflowGeneratorService(
                new LlmProperties(false, "https://api.openai.com/v1", "", "gpt-4o-mini"),
                new ObjectMapper(),
                testCaseService
        );

        assertThatThrownBy(() -> service.generateFromAi(
                projectId,
                new GenerateFromAiRequest("Checkout coupon flow", 3),
                principal
        )).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("LLM_ENABLED=true");
    }

    @Test
    void parsesMarkdownFencedJsonAndPersistsDraftCases() {
        AiWorkflowGeneratorService service = new AiWorkflowGeneratorService(
                new LlmProperties(true, "https://api.openai.com/v1", "sk-test", "gpt-4o-mini"),
                new ObjectMapper(),
                testCaseService
        );

        AtomicInteger seq = new AtomicInteger(1);
        when(testCaseService.createTestCase(eq(projectId), any(CreateTestCaseRequest.class), eq(principal)))
                .thenAnswer(inv -> {
                    CreateTestCaseRequest req = inv.getArgument(1);
                    return new TestCaseDetailResponse(
                            UUID.randomUUID(), projectId, null, null,
                            "PAY-TC-00" + seq.getAndIncrement(),
                            req.title(), req.description(), req.preconditions(),
                            req.priority(), req.testType(), TestCaseStatus.DRAFT,
                            1, List.of(), principal.getId(), principal.getId(),
                            null, Instant.now(), Instant.now(), 0L
                    );
                });

        String fenced = """
                ```json
                {
                  "cases": [
                    {
                      "title": "Apply valid coupon code",
                      "description": "Applies 20% off coupon",
                      "priority": "HIGH",
                      "testType": "FUNCTIONAL",
                      "steps": [
                        { "action": "Enter SAVE20", "testData": "SAVE20", "expectedResult": "Discount applied" }
                      ]
                    },
                    {
                      "title": "Reject expired coupon code",
                      "description": "Shows error for expired code",
                      "priority": "MEDIUM",
                      "testType": "INVALID_TYPE",
                      "steps": [
                        { "action": "Enter OLD10", "expectedResult": "Error message shown" }
                      ]
                    }
                  ]
                }
                ```
                """;

        GenerateWorkflowsResponse res = service.parseAndPersistCases(projectId, fenced, 5, principal);

        assertThat(res.createdCount()).isEqualTo(2);
        assertThat(res.created()).extracting("category").containsOnly("AI_GENERATED");
    }

    @Test
    void rejectsInvalidJsonFromLlm() {
        AiWorkflowGeneratorService service = new AiWorkflowGeneratorService(
                new LlmProperties(true, "https://api.openai.com/v1", "sk-test", "gpt-4o-mini"),
                new ObjectMapper(),
                testCaseService
        );

        assertThatThrownBy(() -> service.parseAndPersistCases(projectId, "not json at all", 5, principal))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("valid JSON");
    }

    @Test
    void respectsMaxCasesCap() {
        AiWorkflowGeneratorService service = new AiWorkflowGeneratorService(
                new LlmProperties(true, "https://api.openai.com/v1", "sk-test", "gpt-4o-mini"),
                new ObjectMapper(),
                testCaseService
        );
        when(testCaseService.createTestCase(eq(projectId), any(CreateTestCaseRequest.class), eq(principal)))
                .thenReturn(new TestCaseDetailResponse(
                        UUID.randomUUID(), projectId, null, null, "PAY-TC-001",
                        "title", "desc", null, TestPriority.HIGH, TestType.FUNCTIONAL, TestCaseStatus.DRAFT,
                        1, List.of(), principal.getId(), principal.getId(),
                        null, Instant.now(), Instant.now(), 0L
                ));

        String json = """
                {
                  "cases": [
                    { "title": "Case 1", "steps": [{ "action": "a", "expectedResult": "b" }] },
                    { "title": "Case 2", "steps": [{ "action": "a", "expectedResult": "b" }] }
                  ]
                }
                """;

        GenerateWorkflowsResponse res = service.parseAndPersistCases(projectId, json, 1, principal);
        assertThat(res.createdCount()).isEqualTo(1);
    }
}
