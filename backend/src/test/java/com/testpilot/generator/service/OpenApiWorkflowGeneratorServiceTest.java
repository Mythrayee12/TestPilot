package com.testpilot.generator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromOpenApiRequest;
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
class OpenApiWorkflowGeneratorServiceTest {

    private static final String SAMPLE_OPENAPI = """
            {
              "openapi": "3.0.1",
              "security": [{ "bearerAuth": [] }],
              "paths": {
                "/api/v1/orders": {
                  "post": {
                    "summary": "Create order",
                    "tags": ["Orders"],
                    "requestBody": {
                      "content": {
                        "application/json": {
                          "schema": {
                            "properties": {
                              "amount": { "type": "number" },
                              "currency": { "type": "string" }
                            }
                          }
                        }
                      }
                    },
                    "responses": {
                      "201": { "description": "Created" }
                    }
                  }
                },
                "/api/v1/health": {
                  "get": {
                    "summary": "Health check",
                    "security": [],
                    "responses": {
                      "200": { "description": "OK" }
                    }
                  }
                }
              }
            }
            """;

    @Mock
    private TestCaseService testCaseService;

    private OpenApiWorkflowGeneratorService service;
    private UUID projectId;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        service = new OpenApiWorkflowGeneratorService(new ObjectMapper(), testCaseService);
        projectId = UUID.randomUUID();
        principal = new UserPrincipal(UUID.randomUUID(), "qa@testpilot.local", "qa", "pw", true, Set.of(RoleName.QA_ENGINEER));
    }

    @Test
    void generatesHappyNegativeAndSecurityCasesFromOpenApi() {
        AtomicInteger seq = new AtomicInteger(1);
        when(testCaseService.createTestCase(eq(projectId), any(CreateTestCaseRequest.class), eq(principal)))
                .thenAnswer(inv -> {
                    CreateTestCaseRequest req = inv.getArgument(1);
                    return new TestCaseDetailResponse(
                            UUID.randomUUID(), projectId, null, null,
                            "PAY-TC-00" + seq.getAndIncrement(),
                            req.title(), req.description(), req.preconditions(),
                            req.priority(), req.testType(), req.status(),
                            1, List.of(), principal.getId(), principal.getId(),
                            null, Instant.now(), Instant.now(), 0L
                    );
                });

        GenerateWorkflowsResponse res = service.generateFromOpenApi(
                projectId,
                new GenerateFromOpenApiRequest(SAMPLE_OPENAPI, true, 10),
                principal
        );

        assertThat(res.totalEndpointsScanned()).isEqualTo(2);
        // POST /orders -> happy + negative + security (3), GET /health -> happy only (1)
        assertThat(res.createdCount()).isEqualTo(4);
        assertThat(res.created()).extracting("category")
                .containsExactly("HAPPY_PATH", "NEGATIVE", "SECURITY", "HAPPY_PATH");
        verify(testCaseService, times(4)).createTestCase(eq(projectId), any(CreateTestCaseRequest.class), eq(principal));
    }

    @Test
    void skipsNegativeAndSecurityCasesWhenDisabled() {
        when(testCaseService.createTestCase(eq(projectId), any(CreateTestCaseRequest.class), eq(principal)))
                .thenReturn(new TestCaseDetailResponse(
                        UUID.randomUUID(), projectId, null, null, "PAY-TC-001",
                        "title", "desc", null, TestPriority.HIGH, TestType.INTEGRATION, TestCaseStatus.DRAFT,
                        1, List.of(), principal.getId(), principal.getId(),
                        null, Instant.now(), Instant.now(), 0L
                ));

        GenerateWorkflowsResponse res = service.generateFromOpenApi(
                projectId,
                new GenerateFromOpenApiRequest(SAMPLE_OPENAPI, false, 10),
                principal
        );

        assertThat(res.totalEndpointsScanned()).isEqualTo(2);
        assertThat(res.createdCount()).isEqualTo(2);
    }

    @Test
    void respectsMaxEndpointsLimit() {
        when(testCaseService.createTestCase(eq(projectId), any(CreateTestCaseRequest.class), eq(principal)))
                .thenReturn(new TestCaseDetailResponse(
                        UUID.randomUUID(), projectId, null, null, "PAY-TC-001",
                        "title", "desc", null, TestPriority.HIGH, TestType.INTEGRATION, TestCaseStatus.DRAFT,
                        1, List.of(), principal.getId(), principal.getId(),
                        null, Instant.now(), Instant.now(), 0L
                ));

        GenerateWorkflowsResponse res = service.generateFromOpenApi(
                projectId,
                new GenerateFromOpenApiRequest(SAMPLE_OPENAPI, false, 1),
                principal
        );

        assertThat(res.totalEndpointsScanned()).isEqualTo(1);
        assertThat(res.createdCount()).isEqualTo(1);
    }

    @Test
    void rejectsInvalidJson() {
        assertThatThrownBy(() -> service.generateFromOpenApi(
                projectId,
                new GenerateFromOpenApiRequest("{not-valid-json", true, 10),
                principal
        )).isInstanceOf(BusinessRuleException.class);
    }
}
