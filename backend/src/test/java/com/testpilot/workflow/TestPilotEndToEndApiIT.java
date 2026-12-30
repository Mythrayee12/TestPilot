package com.testpilot.workflow;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import com.testpilot.support.PostgresIntegrationTestBase;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TestPilotEndToEndApiIT extends PostgresIntegrationTestBase {

    @LocalServerPort
    private int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.basePath = "";
    }

    @Test
    void completeQaLifecycle_projectsCasesSuitesCyclesExecutionsDefectsAutomationAnalyticsAndInsights() {
        // 1. Register QA owner, Developer, and Outsider
        String qaToken = register("qa.e2e@testpilot.local", "qa_e2e", "QaPass123!", "QA Owner", "QA_ENGINEER");
        Response devReg = registerResponse("dev.e2e@testpilot.local", "dev_e2e", "DevPass123!", "Dev Member", "DEVELOPER");
        String devId = devReg.jsonPath().getString("user.id");
        String devToken = devReg.jsonPath().getString("accessToken");
        String outsiderToken = register("out.e2e@testpilot.local", "out_e2e", "OutPass123!", "Outsider", "DEVELOPER");

        // 2. Create project & normalized module
        String projectKey = "E2E" + UUID.randomUUID().toString().substring(0, 4).toUpperCase().replaceAll("[^A-Z0-9]", "X");
        Response projectRes = given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("projectKey", projectKey, "name", "Payments Platform", "description", "Core checkout QA"))
                .when()
                .post("/api/v1/projects")
                .then()
                .statusCode(201)
                .body("projectKey", equalTo(projectKey))
                .extract().response();

        String projectId = projectRes.jsonPath().getString("id");
        Long initialVersion = projectRes.jsonPath().getLong("version");

        // Outsider cannot read project -> 403
        given()
                .header("Authorization", "Bearer " + outsiderToken)
                .when()
                .get("/api/v1/projects/" + projectId)
                .then()
                .statusCode(403);

        // Concurrent stale version update -> 409
        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("name", "Updated Once", "description", "v1"))
                .when()
                .put("/api/v1/projects/" + projectId)
                .then()
                .statusCode(200);

        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("name", "Stale Write", "description", "stale", "version", initialVersion))
                .when()
                .put("/api/v1/projects/" + projectId)
                .then()
                .statusCode(409)
                .body("code", equalTo("OPTIMISTIC_LOCK_CONFLICT"));

        // Empty-DB analytics safety
        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .get("/api/v1/projects/" + projectId + "/analytics")
                .then()
                .statusCode(200)
                .body("totalTestCases", equalTo(0))
                .body("totalExecutions", equalTo(0))
                .body("passPercentage", equalTo(0.0f));

        // Add developer member & module
        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("userId", devId, "projectRole", "DEVELOPER"))
                .when()
                .post("/api/v1/projects/" + projectId + "/members")
                .then()
                .statusCode(201);

        String moduleId = given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("name", "Checkout", "description", "Payment flow"))
                .when()
                .post("/api/v1/projects/" + projectId + "/modules")
                .then()
                .statusCode(201)
                .extract().jsonPath().getString("id");

        // 3. Test cases: create, update (creates v2 snapshot), duplicate, archive
        Response tc1Res = given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "moduleId", moduleId,
                        "title", "Card checkout succeeds",
                        "priority", "CRITICAL",
                        "testType", "E2E",
                        "steps", List.of(
                                Map.of("action", "Add item to cart", "expectedResult", "Cart badge shows 1"),
                                Map.of("action", "Pay with valid card", "expectedResult", "Order confirmed")
                        )
                ))
                .when()
                .post("/api/v1/projects/" + projectId + "/test-cases")
                .then()
                .statusCode(201)
                .body("currentVersion", equalTo(1))
                .body("steps", hasSize(2))
                .extract().response();

        String tc1Id = tc1Res.jsonPath().getString("id");
        String tc1Key = tc1Res.jsonPath().getString("caseKey");

        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "moduleId", moduleId,
                        "title", "Card checkout succeeds with receipt",
                        "priority", "CRITICAL",
                        "testType", "E2E",
                        "changeSummary", "Added receipt verification step",
                        "steps", List.of(
                                Map.of("action", "Add item", "expectedResult", "Badge is 1"),
                                Map.of("action", "Complete payment", "expectedResult", "Receipt emailed")
                        )
                ))
                .when()
                .put("/api/v1/projects/" + projectId + "/test-cases/" + tc1Id)
                .then()
                .statusCode(200)
                .body("currentVersion", equalTo(2));

        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .get("/api/v1/projects/" + projectId + "/test-cases/" + tc1Id + "/versions")
                .then()
                .statusCode(200)
                .body("$", hasSize(2));

        String archivedCaseId = given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .post("/api/v1/projects/" + projectId + "/test-cases/" + tc1Id + "/duplicate")
                .then()
                .statusCode(201)
                .extract().jsonPath().getString("id");

        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .post("/api/v1/projects/" + projectId + "/test-cases/" + archivedCaseId + "/archive")
                .then()
                .statusCode(200)
                .body("status", equalTo("ARCHIVED"));

        // 4. Test suite + reject archived test case
        String suiteId = given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("name", "Smoke Suite", "assigneeId", devId))
                .when()
                .post("/api/v1/projects/" + projectId + "/test-suites")
                .then()
                .statusCode(201)
                .extract().jsonPath().getString("id");

        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("testCaseId", tc1Id))
                .when()
                .post("/api/v1/projects/" + projectId + "/test-suites/" + suiteId + "/cases")
                .then()
                .statusCode(201)
                .body("testCases", hasSize(1));

        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("testCaseId", archivedCaseId))
                .when()
                .post("/api/v1/projects/" + projectId + "/test-suites/" + suiteId + "/cases")
                .then()
                .statusCode(422);

        // 5. Cycle + execution + reject executing archived test case
        String cycleId = given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("name", "Release 1.0", "environment", "staging", "suiteIds", List.of(suiteId)))
                .when()
                .post("/api/v1/projects/" + projectId + "/test-cycles")
                .then()
                .statusCode(201)
                .extract().jsonPath().getString("id");

        // Executing archived test case -> 422
        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("testCaseId", archivedCaseId, "status", "PASS"))
                .when()
                .post("/api/v1/projects/" + projectId + "/test-cycles/" + cycleId + "/executions")
                .then()
                .statusCode(422);

        String failedExecId = given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "testCaseId", tc1Id,
                        "suiteId", suiteId,
                        "status", "FAIL",
                        "actualResult", "500 on payment capture",
                        "durationMs", 1240
                ))
                .when()
                .post("/api/v1/projects/" + projectId + "/test-cycles/" + cycleId + "/executions")
                .then()
                .statusCode(201)
                .body("attemptNumber", equalTo(1))
                .body("testCaseVersion", equalTo(2))
                .extract().jsonPath().getString("id");

        // 6. Defect from failed execution + invalid transition + valid reopen flow
        String defectId = given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "title", "Checkout returns 500",
                        "description", "Reproduced in staging",
                        "severity", "CRITICAL",
                        "priority", "CRITICAL",
                        "sourceExecutionId", failedExecId,
                        "assigneeId", devId
                ))
                .when()
                .post("/api/v1/projects/" + projectId + "/defects")
                .then()
                .statusCode(201)
                .body("status", equalTo("OPEN"))
                .extract().jsonPath().getString("id");

        // Invalid transition OPEN -> CLOSED -> 422
        given()
                .header("Authorization", "Bearer " + devToken)
                .contentType(ContentType.JSON)
                .body(Map.of("status", "CLOSED"))
                .when()
                .patch("/api/v1/projects/" + projectId + "/defects/" + defectId + "/status")
                .then()
                .statusCode(422);

        transitionDefect(projectId, defectId, devToken, "IN_PROGRESS");
        transitionDefect(projectId, defectId, devToken, "RESOLVED");
        transitionDefect(projectId, defectId, qaToken, "VERIFIED");
        transitionDefect(projectId, defectId, qaToken, "CLOSED");

        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("status", "REOPENED", "reason", "Regressed in build 42"))
                .when()
                .patch("/api/v1/projects/" + projectId + "/defects/" + defectId + "/status")
                .then()
                .statusCode(200)
                .body("reopenCount", equalTo(1));

        given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("body", "Attached trace in CI"))
                .when()
                .post("/api/v1/projects/" + projectId + "/defects/" + defectId + "/comments")
                .then()
                .statusCode(201);

        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .get("/api/v1/projects/" + projectId + "/defects/" + defectId + "/history")
                .then()
                .statusCode(200)
                .body("$", hasSize(6));

        // 7. Automation integration (Playwright API key + idempotency + rejected ref)
        String apiKey = given()
                .header("Authorization", "Bearer " + qaToken)
                .contentType(ContentType.JSON)
                .body(Map.of("name", "GitHub Actions Playwright"))
                .when()
                .post("/api/v1/projects/" + projectId + "/automation-clients")
                .then()
                .statusCode(201)
                .body("apiKey", notNullValue())
                .extract().jsonPath().getString("apiKey");

        // Missing API key -> 401
        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "projectKey", projectKey,
                        "externalRunId", "gh-run-1",
                        "results", List.of(Map.of("caseKey", tc1Key, "status", "PASS"))
                ))
                .when()
                .post("/api/v1/automation/runs")
                .then()
                .statusCode(401);

        // Valid ingestion (1 accepted + 1 rejected invalid reference)
        given()
                .header("X-API-Key", apiKey)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "projectKey", projectKey,
                        "cycleId", cycleId,
                        "externalRunId", "gh-run-1",
                        "sourceFramework", "PLAYWRIGHT",
                        "branch", "main",
                        "results", List.of(
                                Map.of("caseKey", tc1Key, "status", "PASS", "durationMs", 450),
                                Map.of("caseKey", tc1Key, "status", "FAIL", "durationMs", 520),
                                Map.of("caseKey", "NOPE-999", "status", "PASS")
                        )
                ))
                .when()
                .post("/api/v1/automation/runs")
                .then()
                .statusCode(201)
                .body("acceptedCount", equalTo(2))
                .body("rejectedResults", hasSize(1));

        // Duplicate submission -> 409
        given()
                .header("X-API-Key", apiKey)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "projectKey", projectKey,
                        "externalRunId", "gh-run-1",
                        "results", List.of(Map.of("caseKey", tc1Key, "status", "PASS"))
                ))
                .when()
                .post("/api/v1/automation/runs")
                .then()
                .statusCode(409);

        // 8. Analytics, CSV export & Quality Insights
        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .get("/api/v1/projects/" + projectId + "/analytics")
                .then()
                .statusCode(200)
                .body("totalTestCases", equalTo(2))
                .body("totalExecutions", equalTo(3))
                .body("totalDefects", equalTo(1));

        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .get("/api/v1/projects/" + projectId + "/analytics/export?format=csv")
                .then()
                .statusCode(200)
                .contentType(containsString("text/csv"))
                .body(containsString("Section,Metric,Value"));

        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .get("/api/v1/projects/" + projectId + "/insights")
                .then()
                .statusCode(200)
                .body("repeatedlyFailingAndFlakyTests", hasSize(1));

        // 9. Outsider cannot delete project -> 403; Owner deletes project with all child records -> 204
        given()
                .header("Authorization", "Bearer " + outsiderToken)
                .when()
                .delete("/api/v1/projects/" + projectId)
                .then()
                .statusCode(403);

        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .delete("/api/v1/projects/" + projectId)
                .then()
                .statusCode(204);

        given()
                .header("Authorization", "Bearer " + qaToken)
                .when()
                .get("/api/v1/projects/" + projectId)
                .then()
                .statusCode(403);
    }

    private void transitionDefect(String projectId, String defectId, String token, String nextStatus) {
        given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(Map.of("status", nextStatus))
                .when()
                .patch("/api/v1/projects/" + projectId + "/defects/" + defectId + "/status")
                .then()
                .statusCode(200)
                .body("status", equalTo(nextStatus));
    }

    private String register(String email, String username, String password, String fullName, String role) {
        return registerResponse(email, username, password, fullName, role).jsonPath().getString("accessToken");
    }

    private Response registerResponse(String email, String username, String password, String fullName, String role) {
        return given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "email", email,
                        "username", username,
                        "password", password,
                        "fullName", fullName,
                        "role", role
                ))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(201)
                .extract().response();
    }
}
