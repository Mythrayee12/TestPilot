package com.testpilot.generator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromOpenApiRequest;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateWorkflowsResponse;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GeneratedTestCaseSummary;
import com.testpilot.security.UserPrincipal;
import com.testpilot.testcase.dto.TestCaseDtos.CreateTestCaseRequest;
import com.testpilot.testcase.dto.TestCaseDtos.TestCaseDetailResponse;
import com.testpilot.testcase.dto.TestCaseDtos.TestStepRequest;
import com.testpilot.testcase.entity.TestCaseStatus;
import com.testpilot.testcase.entity.TestPriority;
import com.testpilot.testcase.entity.TestType;
import com.testpilot.testcase.service.TestCaseService;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OpenApiWorkflowGeneratorService {

    private static final Set<String> SUPPORTED_METHODS = Set.of("get", "post", "put", "patch", "delete");
    private static final int DEFAULT_MAX_ENDPOINTS = 25;

    private final ObjectMapper objectMapper;
    private final TestCaseService testCaseService;

    public OpenApiWorkflowGeneratorService(ObjectMapper objectMapper, TestCaseService testCaseService) {
        this.objectMapper = objectMapper;
        this.testCaseService = testCaseService;
    }

    @Transactional
    public GenerateWorkflowsResponse generateFromOpenApi(
            UUID projectId,
            GenerateFromOpenApiRequest request,
            UserPrincipal principal
    ) {
        JsonNode root;
        try {
            root = objectMapper.readTree(request.openApiJson());
        } catch (Exception ex) {
            throw new BusinessRuleException("Invalid JSON: could not parse OpenAPI specification");
        }

        JsonNode pathsNode = root.path("paths");
        if (!pathsNode.isObject() || pathsNode.isEmpty()) {
            throw new BusinessRuleException("OpenAPI specification must contain a non-empty 'paths' object");
        }

        boolean includeNegative = request.includeNegativeCases() == null || request.includeNegativeCases();
        int maxEndpoints = request.maxEndpoints() == null ? DEFAULT_MAX_ENDPOINTS : request.maxEndpoints();
        boolean globalSecurity = root.path("security").isArray() && !root.path("security").isEmpty();

        List<GeneratedTestCaseSummary> created = new ArrayList<>();
        int scanned = 0;

        Iterator<Map.Entry<String, JsonNode>> pathIt = pathsNode.fields();
        while (pathIt.hasNext() && scanned < maxEndpoints) {
            Map.Entry<String, JsonNode> pathEntry = pathIt.next();
            String path = pathEntry.getKey();
            JsonNode pathItem = pathEntry.getValue();
            if (!pathItem.isObject()) {
                continue;
            }

            Iterator<Map.Entry<String, JsonNode>> methodIt = pathItem.fields();
            while (methodIt.hasNext() && scanned < maxEndpoints) {
                Map.Entry<String, JsonNode> opEntry = methodIt.next();
                String methodLower = opEntry.getKey().toLowerCase(Locale.ROOT);
                if (!SUPPORTED_METHODS.contains(methodLower)) {
                    continue;
                }

                String method = methodLower.toUpperCase(Locale.ROOT);
                JsonNode op = opEntry.getValue();
                scanned++;

                String summary = op.path("summary").asText("").trim();
                String label = summary.isEmpty() ? method + " " + path : summary;
                String tag = firstTag(op);
                String successCode = findSuccessStatusCode(op);
                boolean hasBody = op.has("requestBody") && op.path("requestBody").isObject();
                boolean hasRequiredParams = hasRequiredParameter(op);
                boolean requiresAuth = op.has("security")
                        ? (op.path("security").isArray() && !op.path("security").isEmpty())
                        : globalSecurity;

                // 1. Happy path workflow
                List<TestStepRequest> happySteps = new ArrayList<>();
                happySteps.add(new TestStepRequest(
                        "Prepare valid request data for " + method + " " + path,
                        extractSampleHints(op),
                        "All required parameters and payload fields are populated"
                ));
                happySteps.add(new TestStepRequest(
                        "Send " + method + " request to " + path,
                        requiresAuth ? "Include valid Authorization header" : "No authentication required",
                        "Server responds with HTTP " + successCode + " and valid JSON body"
                ));

                TestCaseDetailResponse happyCase = testCaseService.createTestCase(
                        projectId,
                        new CreateTestCaseRequest(
                                null,
                                truncate("[" + method + "] " + label, 255),
                                buildDescription("HAPPY_PATH", method, path, tag, op),
                                requiresAuth ? "Valid authenticated session or API key is available." : null,
                                TestPriority.HIGH,
                                TestType.INTEGRATION,
                                TestCaseStatus.DRAFT,
                                happySteps
                        ),
                        principal
                );
                created.add(new GeneratedTestCaseSummary(happyCase.id(), happyCase.caseKey(), happyCase.title(), method, path, "HAPPY_PATH"));

                // 2. Negative / validation workflow
                if (includeNegative && (hasBody || hasRequiredParams)) {
                    List<TestStepRequest> negSteps = List.of(
                            new TestStepRequest(
                                    "Send " + method + " " + path + " with missing or invalid required fields",
                                    hasBody ? "{}" : "Omit required path/query parameter",
                                    "Server rejects the request with HTTP 400 or 422 and a clear validation message"
                            )
                    );
                    TestCaseDetailResponse negCase = testCaseService.createTestCase(
                            projectId,
                            new CreateTestCaseRequest(
                                    null,
                                    truncate("[" + method + "] Validation error for " + label, 255),
                                    buildDescription("NEGATIVE", method, path, tag, op),
                                    "Endpoint is reachable.",
                                    TestPriority.MEDIUM,
                                    TestType.INTEGRATION,
                                    TestCaseStatus.DRAFT,
                                    negSteps
                            ),
                            principal
                    );
                    created.add(new GeneratedTestCaseSummary(negCase.id(), negCase.caseKey(), negCase.title(), method, path, "NEGATIVE"));
                }

                // 3. Unauthorized access workflow
                if (includeNegative && requiresAuth) {
                    List<TestStepRequest> authSteps = List.of(
                            new TestStepRequest(
                                    "Send " + method + " " + path + " without an Authorization header",
                                    "No Bearer token / API key",
                                    "Server rejects the request with HTTP 401 Unauthorized or 403 Forbidden"
                            )
                    );
                    TestCaseDetailResponse authCase = testCaseService.createTestCase(
                            projectId,
                            new CreateTestCaseRequest(
                                    null,
                                    truncate("[" + method + "] Unauthorized access blocked for " + label, 255),
                                    buildDescription("SECURITY", method, path, tag, op),
                                    "No authentication credentials attached.",
                                    TestPriority.HIGH,
                                    TestType.SECURITY,
                                    TestCaseStatus.DRAFT,
                                    authSteps
                            ),
                            principal
                    );
                    created.add(new GeneratedTestCaseSummary(authCase.id(), authCase.caseKey(), authCase.title(), method, path, "SECURITY"));
                }
            }
        }

        return new GenerateWorkflowsResponse(scanned, created.size(), created);
    }

    private String firstTag(JsonNode op) {
        JsonNode tags = op.path("tags");
        if (tags.isArray() && !tags.isEmpty()) {
            return tags.get(0).asText("");
        }
        return "";
    }

    private String findSuccessStatusCode(JsonNode op) {
        JsonNode responses = op.path("responses");
        if (responses.isObject()) {
            Iterator<String> it = responses.fieldNames();
            while (it.hasNext()) {
                String code = it.next();
                if (code.startsWith("2")) {
                    return code;
                }
            }
        }
        return "200";
    }

    private boolean hasRequiredParameter(JsonNode op) {
        JsonNode params = op.path("parameters");
        if (!params.isArray()) {
            return false;
        }
        for (JsonNode p : params) {
            if (p.path("required").asBoolean(false)) {
                return true;
            }
        }
        return false;
    }

    private String extractSampleHints(JsonNode op) {
        List<String> hints = new ArrayList<>();
        JsonNode params = op.path("parameters");
        if (params.isArray()) {
            for (JsonNode p : params) {
                String name = p.path("name").asText("");
                String in = p.path("in").asText("");
                if (!name.isEmpty()) {
                    hints.add(in + ":" + name);
                }
            }
        }
        JsonNode jsonProps = op.path("requestBody").path("content").path("application/json").path("schema").path("properties");
        if (jsonProps.isObject()) {
            Iterator<String> fields = jsonProps.fieldNames();
            while (fields.hasNext()) {
                hints.add("body:" + fields.next());
            }
        }
        return hints.isEmpty() ? "Default valid payload" : String.join(", ", hints);
    }

    private String buildDescription(String category, String method, String path, String tag, JsonNode op) {
        StringBuilder sb = new StringBuilder();
        sb.append("Auto-generated ").append(category.replace('_', ' ').toLowerCase(Locale.ROOT))
                .append(" workflow from OpenAPI spec for ").append(method).append(" ").append(path).append(".");
        if (!tag.isEmpty()) {
            sb.append(" Tag: ").append(tag).append(".");
        }
        String opDesc = op.path("description").asText("").trim();
        if (!opDesc.isEmpty()) {
            sb.append(" ").append(opDesc);
        }
        return sb.toString();
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
