package com.testpilot.generator.service;

import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.DiscoveredForm;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.DiscoveredPage;
import com.testpilot.generator.dto.WorkflowGeneratorDtos.GenerateFromDiscoveryRequest;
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
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiscoveryWorkflowGeneratorService {

    private static final int DEFAULT_MAX_PAGES = 20;

    private final TestCaseService testCaseService;

    public DiscoveryWorkflowGeneratorService(TestCaseService testCaseService) {
        this.testCaseService = testCaseService;
    }

    @Transactional
    public GenerateWorkflowsResponse generateFromDiscovery(
            UUID projectId,
            GenerateFromDiscoveryRequest request,
            UserPrincipal principal
    ) {
        if (request.pages() == null || request.pages().isEmpty()) {
            throw new BusinessRuleException("Discovery payload must contain at least one discovered page");
        }

        boolean includeNegative = request.includeNegativeCases() == null || request.includeNegativeCases();
        int maxPages = request.maxPages() == null ? DEFAULT_MAX_PAGES : request.maxPages();

        List<GeneratedTestCaseSummary> created = new ArrayList<>();
        int scanned = 0;

        for (DiscoveredPage page : request.pages()) {
            if (scanned >= maxPages) {
                break;
            }
            scanned++;
            String pageUrl = page.url().trim();
            String pageTitle = (page.title() == null || page.title().isBlank()) ? pageUrl : page.title().trim();

            // 1. Page load smoke test
            TestCaseDetailResponse smoke = testCaseService.createTestCase(
                    projectId,
                    new CreateTestCaseRequest(
                            null,
                            truncate("Page loads cleanly: " + pageTitle, 255),
                            "Auto-generated smoke workflow from Playwright URL discovery for " + pageUrl,
                            "Target application is reachable.",
                            TestPriority.MEDIUM,
                            TestType.SMOKE,
                            TestCaseStatus.DRAFT,
                            List.of(
                                    new TestStepRequest("Navigate to " + pageUrl, null, "Page renders without console or HTTP errors"),
                                    new TestStepRequest("Verify primary heading and navigation are visible", pageTitle, "Expected UI layout is displayed")
                            )
                    ),
                    principal
            );
            created.add(new GeneratedTestCaseSummary(smoke.id(), smoke.caseKey(), smoke.title(), "UI", pageUrl, "SMOKE"));

            // 2. Form workflows
            if (page.forms() != null) {
                for (DiscoveredForm form : page.forms()) {
                    String formLabel = (form.name() == null || form.name().isBlank()) ? "Form" : form.name().trim();
                    String fieldList = (form.fields() == null || form.fields().isEmpty())
                            ? "visible form fields"
                            : String.join(", ", form.fields());

                    TestCaseDetailResponse formCase = testCaseService.createTestCase(
                            projectId,
                            new CreateTestCaseRequest(
                                    null,
                                    truncate("Submit " + formLabel + " on " + pageTitle, 255),
                                    "Auto-generated functional workflow for discovered form on " + pageUrl,
                                    "User is on " + pageUrl,
                                    TestPriority.HIGH,
                                    TestType.FUNCTIONAL,
                                    TestCaseStatus.DRAFT,
                                    List.of(
                                            new TestStepRequest("Navigate to " + pageUrl, null, "Form is visible"),
                                            new TestStepRequest("Fill in " + fieldList + " with valid values", fieldList, "Inputs accept valid data"),
                                            new TestStepRequest("Submit " + formLabel, null, "Submission succeeds with expected feedback or redirect")
                                    )
                            ),
                            principal
                    );
                    created.add(new GeneratedTestCaseSummary(formCase.id(), formCase.caseKey(), formCase.title(), "UI", pageUrl, "FUNCTIONAL"));

                    if (includeNegative) {
                        TestCaseDetailResponse negCase = testCaseService.createTestCase(
                                projectId,
                                new CreateTestCaseRequest(
                                        null,
                                        truncate("Validation errors on " + formLabel + " (" + pageTitle + ")", 255),
                                        "Auto-generated negative workflow for discovered form on " + pageUrl,
                                        "User is on " + pageUrl,
                                        TestPriority.MEDIUM,
                                        TestType.FUNCTIONAL,
                                        TestCaseStatus.DRAFT,
                                        List.of(
                                                new TestStepRequest("Navigate to " + pageUrl, null, "Form is visible"),
                                                new TestStepRequest("Leave required fields empty or enter invalid values and submit " + formLabel, null, "Clear validation messages are displayed and invalid submission is blocked")
                                        )
                                ),
                                principal
                        );
                        created.add(new GeneratedTestCaseSummary(negCase.id(), negCase.caseKey(), negCase.title(), "UI", pageUrl, "NEGATIVE"));
                    }
                }
            }
        }

        return new GenerateWorkflowsResponse(scanned, created.size(), created);
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
