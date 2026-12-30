package com.testpilot.generator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.generator.config.LlmProperties;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromAiRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateScriptRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateScriptResponse;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateWorkflowsResponse;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GeneratedTestCaseSummary;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.dto.TestCaseDtos.CreateTestCaseRequest;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseDetailResponse;
import com.testpilot.testcase.dto.TestCaseDtos.TestStepRequest;
import com.testpilot.testcase.dto.TestCaseDtos.TestStepResponse;
import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.entity.TestType;
import com.testpilot.testcase.service.TestCaseService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

@Service
public class AiWorkflowGeneratorService {

    private static final Logger log = LoggerFactory.getLogger(AiWorkflowGeneratorService.class);
    private static final int DEFAULT_MAX_CASES = 5;

    private static final String SYSTEM_PROMPT = """
            You are a senior QA engineer. Convert the user's feature description or app summary into structured test cases.
            Return ONLY a valid JSON object (no markdown, no explanation) with this exact schema:
            {
              "cases": [
                {
                  "title": "Concise test case title",
                  "description": "What this verifies",
                  "preconditions": "Optional preconditions",
                  "priority": "LOW|MEDIUM|HIGH|CRITICAL",
                  "testType": "FUNCTIONAL|REGRESSION|SMOKE|INTEGRATION|E2E|SECURITY|PERFORMANCE",
                  "steps": [
                    { "action": "User action", "testData": "Optional input", "expectedResult": "Expected outcome" }
                  ]
                }
              ]
            }
            Include both happy-path and negative/edge cases.
            """;

    private static final String SCRIPT_SYSTEM_PROMPT = """
            You are a senior QA automation engineer specializing in Playwright with TypeScript.
            Write a clean, runnable Playwright test file (.spec.ts) using `import { test, expect } from '@playwright/test';`.
            Requirements:
            - Tag the test title with the exact @CASE-KEY provided.
            - Prefer resilient locators (getByRole, getByLabel, getByPlaceholder, getByTestId, or exact name/id attributes from appContext).
            - Include meaningful assertions for every expected result.
            - Use `test.step(...)` for multi-step UI flows, or `request` fixture for API/security flows.
            - Return ONLY raw TypeScript code (no prose explanation).
            """;

    private final LlmProperties llmProperties;
    private final ObjectMapper objectMapper;
    private final TestCaseService testCaseService;

    public AiWorkflowGeneratorService(
            LlmProperties llmProperties,
            ObjectMapper objectMapper,
            TestCaseService testCaseService
    ) {
        this.llmProperties = llmProperties;
        this.objectMapper = objectMapper;
        this.testCaseService = testCaseService;
    }

    @Transactional
    public GenerateWorkflowsResponse generateFromAi(
            UUID projectId,
            GenerateFromAiRequest request,
            UserPrincipal principal
    ) {
        if (!llmProperties.isConfigured()) {
            throw new BusinessRuleException(
                    "LLM generation is not configured. Set LLM_ENABLED=true, LLM_BASE_URL, LLM_API_KEY, and LLM_MODEL in your environment."
            );
        }

        int maxCases = request.maxCases() == null ? DEFAULT_MAX_CASES : request.maxCases();
        String userPrompt = "Generate up to " + maxCases + " test cases for:\n\n" + request.prompt().trim();

        String rawContent = callOpenAiCompatibleApi(SYSTEM_PROMPT, userPrompt);
        return parseAndPersistCases(projectId, rawContent, maxCases, principal);
    }

    public GenerateScriptResponse generatePlaywrightScript(
            UUID projectId,
            UUID testCaseId,
            GenerateScriptRequest request,
            UserPrincipal principal
    ) {
        if (!llmProperties.isConfigured()) {
            throw new BusinessRuleException(
                    "LLM generation is not configured. Set LLM_ENABLED=true, LLM_BASE_URL, LLM_API_KEY, and LLM_MODEL in your environment."
            );
        }

        TestCaseDetailResponse tc = testCaseService.getTestCase(projectId, testCaseId);
        StringBuilder prompt = new StringBuilder();
        prompt.append("Case Key: @").append(tc.caseKey()).append('\n');
        prompt.append("Title: ").append(tc.title()).append('\n');
        prompt.append("Type: ").append(tc.testType()).append(" | Priority: ").append(tc.priority()).append('\n');
        if (tc.description() != null && !tc.description().isBlank()) {
            prompt.append("Description: ").append(tc.description()).append('\n');
        }
        if (tc.preconditions() != null && !tc.preconditions().isBlank()) {
            prompt.append("Preconditions: ").append(tc.preconditions()).append('\n');
        }
        if (request != null && request.targetUrl() != null && !request.targetUrl().isBlank()) {
            prompt.append("Target URL: ").append(request.targetUrl().trim()).append('\n');
        }
        if (request != null && request.appContext() != null && !request.appContext().isBlank()) {
            prompt.append("App Context / Known Fields:\n").append(request.appContext().trim()).append('\n');
        }
        prompt.append("\nSteps:\n");
        for (TestStepResponse s : tc.steps()) {
            prompt.append(s.stepNumber()).append(". Action: ").append(s.action());
            if (s.testData() != null && !s.testData().isBlank()) {
                prompt.append(" [Data: ").append(s.testData()).append(']');
            }
            prompt.append(" -> Expected: ").append(s.expectedResult()).append('\n');
        }

        String raw = callOpenAiCompatibleApi(SCRIPT_SYSTEM_PROMPT, prompt.toString());
        String script = stripMarkdownFence(raw);
        String filename = tc.caseKey().toLowerCase(Locale.ROOT) + ".spec.ts";
        return new GenerateScriptResponse(tc.caseKey(), filename, script);
    }

    protected String callOpenAiCompatibleApi(String systemPrompt, String userPrompt) {
        String endpoint = llmProperties.baseUrl().replaceAll("/+$", "") + "/chat/completions";
        RestClient client = RestClient.builder().build();

        Map<String, Object> body = Map.of(
                "model", llmProperties.model() == null || llmProperties.model().isBlank() ? "gpt-4o-mini" : llmProperties.model(),
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        String responseBody;
        try {
            responseBody = client.post()
                    .uri(endpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + llmProperties.apiKey())
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (Exception ex) {
            log.warn("LLM request failed for endpoint {}: {}", endpoint, ex.getMessage());
            throw new BusinessRuleException("Failed to call configured LLM endpoint: " + ex.getMessage());
        }

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                throw new BusinessRuleException("LLM returned an empty response");
            }
            return content;
        } catch (BusinessRuleException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessRuleException("Could not parse LLM API response envelope");
        }
    }

    GenerateWorkflowsResponse parseAndPersistCases(
            UUID projectId,
            String rawContent,
            int maxCases,
            UserPrincipal principal
    ) {
        String cleaned = stripMarkdownFence(rawContent);
        JsonNode root;
        try {
            root = objectMapper.readTree(cleaned);
        } catch (Exception ex) {
            throw new BusinessRuleException("LLM output was not valid JSON. Please try again with a clearer prompt.");
        }

        JsonNode casesNode = root.path("cases");
        if (!casesNode.isArray() || casesNode.isEmpty()) {
            throw new BusinessRuleException("LLM output did not include a non-empty 'cases' array");
        }

        List<GeneratedTestCaseSummary> created = new ArrayList<>();
        int count = 0;

        for (JsonNode c : casesNode) {
            if (count >= maxCases) {
                break;
            }
            String title = c.path("title").asText("").trim();
            if (title.isEmpty()) {
                continue;
            }
            TestPriority priority = parseEnum(TestPriority.class, c.path("priority").asText("MEDIUM"), TestPriority.MEDIUM);
            TestType testType = parseEnum(TestType.class, c.path("testType").asText("FUNCTIONAL"), TestType.FUNCTIONAL);

            List<TestStepRequest> steps = new ArrayList<>();
            JsonNode stepsNode = c.path("steps");
            if (stepsNode.isArray()) {
                for (JsonNode s : stepsNode) {
                    String action = s.path("action").asText("").trim();
                    String expected = s.path("expectedResult").asText("").trim();
                    if (!action.isEmpty() && !expected.isEmpty()) {
                        String testData = s.path("testData").asText("").trim();
                        steps.add(new TestStepRequest(action, testData.isEmpty() ? null : testData, expected));
                    }
                }
            }
            if (steps.isEmpty()) {
                steps.add(new TestStepRequest("Execute scenario: " + title, null, "Expected behavior is verified"));
            }

            TestCaseDetailResponse saved = testCaseService.createTestCase(
                    projectId,
                    new CreateTestCaseRequest(
                            null,
                            truncate(title, 255),
                            blankToNull(c.path("description").asText("")),
                            blankToNull(c.path("preconditions").asText("")),
                            priority,
                            testType,
                            TestCaseStatus.DRAFT,
                            steps
                    ),
                    principal
            );
            created.add(new GeneratedTestCaseSummary(saved.id(), saved.caseKey(), saved.title(), "AI", testType.name(), "AI_GENERATED"));
            count++;
        }

        return new GenerateWorkflowsResponse(count, created.size(), created);
    }

    private String stripMarkdownFence(String content) {
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            int lastFence = trimmed.lastIndexOf("```");
            if (lastFence >= 0) {
                trimmed = trimmed.substring(0, lastFence);
            }
        }
        return trimmed.trim();
    }

    private <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private String blankToNull(String value) {
        String t = value == null ? "" : value.trim();
        return t.isEmpty() ? null : t;
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
