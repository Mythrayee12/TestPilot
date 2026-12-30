package com.testpilot.auth;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.notNullValue;

import com.testpilot.config.JwtProperties;
import com.testpilot.security.JwtService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.support.PostgresIntegrationTestBase;
import com.testpilot.user.entity.Role;
import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.RefreshTokenRepository;
import com.testpilot.user.repository.RoleRepository;
import com.testpilot.user.repository.UserRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthAndUsersApiIT extends PostgresIntegrationTestBase {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtProperties jwtProperties;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.basePath = "";
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                    audit_logs, defect_history, defect_comments, defects,
                    test_executions, automation_runs, automation_clients,
                    test_cycle_suites, test_cycles, test_suite_cases, test_suites,
                    test_case_versions, test_steps, test_cases,
                    project_modules, project_members, projects,
                    email_verification_tokens, refresh_tokens, user_roles, users
                RESTART IDENTITY CASCADE
                """);
    }

    @Test
    void fullAuthFlow_registerLoginMeRefreshReuseDetectionAndLogout() {
        // 1. Register
        Response registerRes = given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "email", "qa@testpilot.local",
                        "username", "qa_lead",
                        "password", "SecurePass123!",
                        "fullName", "QA Lead"
                ))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(201)
                .header("X-Request-Id", notNullValue())
                .body("tokenType", equalTo("Bearer"))
                .body("accessToken", notNullValue())
                .body("refreshToken", notNullValue())
                .body("user.roles", hasItem("QA_ENGINEER"))
                .extract().response();

        String firstRefresh = registerRes.jsonPath().getString("refreshToken");

        // 2. Duplicate registration rejected with 409
        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "email", "QA@TESTPILOT.LOCAL",
                        "username", "other_user",
                        "password", "SecurePass123!",
                        "fullName", "Other User"
                ))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(409)
                .body("code", equalTo("CONFLICT"));

        // 3. Login with username
        String accessToken = given()
                .contentType(ContentType.JSON)
                .body(Map.of("identifier", "qa_lead", "password", "SecurePass123!"))
                .when()
                .post("/api/v1/auth/login")
                .then()
                .statusCode(200)
                .body("user.username", equalTo("qa_lead"))
                .extract().jsonPath().getString("accessToken");

        // 4. /auth/me succeeds with valid JWT
        given()
                .header("Authorization", "Bearer " + accessToken)
                .when()
                .get("/api/v1/auth/me")
                .then()
                .statusCode(200)
                .body("email", equalTo("qa@testpilot.local"));

        // 5. Refresh rotates token
        String rotatedRefresh = given()
                .contentType(ContentType.JSON)
                .body(Map.of("refreshToken", firstRefresh))
                .when()
                .post("/api/v1/auth/refresh")
                .then()
                .statusCode(200)
                .body("refreshToken", notNullValue())
                .extract().jsonPath().getString("refreshToken");

        // 6. Reusing rotated token fails with 401 and revokes active tokens
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("refreshToken", firstRefresh))
                .when()
                .post("/api/v1/auth/refresh")
                .then()
                .statusCode(401)
                .body("code", equalTo("TOKEN_INVALID"));

        given()
                .contentType(ContentType.JSON)
                .body(Map.of("refreshToken", rotatedRefresh))
                .when()
                .post("/api/v1/auth/refresh")
                .then()
                .statusCode(401);

        // 7. Logout is idempotent
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("refreshToken", rotatedRefresh))
                .when()
                .post("/api/v1/auth/logout")
                .then()
                .statusCode(204);
    }

    @Test
    void securityNegatives_adminEscalationInvalidLoginExpiredTokenAndValidation() {
        // Self-register as ADMIN -> 403
        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "email", "attacker@testpilot.local",
                        "username", "attacker",
                        "password", "SecurePass123!",
                        "fullName", "Attacker",
                        "role", "ADMIN"
                ))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(403)
                .body("code", equalTo("FORBIDDEN"));

        // Missing/invalid fields -> 400 with fieldErrors
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("email", "not-an-email", "username", "a", "password", "short", "fullName", ""))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(400)
                .body("code", equalTo("VALIDATION_ERROR"))
                .body("fieldErrors.field", hasItems("email", "username", "password", "fullName"));

        // Malformed JSON -> 400
        given()
                .contentType(ContentType.JSON)
                .body("{not valid json")
                .when()
                .post("/api/v1/auth/login")
                .then()
                .statusCode(400)
                .body("code", equalTo("MALFORMED_REQUEST"));

        // Invalid login -> 401
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("identifier", "nobody@testpilot.local", "password", "wrong"))
                .when()
                .post("/api/v1/auth/login")
                .then()
                .statusCode(401)
                .body("code", equalTo("INVALID_CREDENTIALS"));

        // Missing JWT -> 401
        given()
                .when()
                .get("/api/v1/auth/me")
                .then()
                .statusCode(401)
                .body("code", equalTo("UNAUTHORIZED"));

        // Expired JWT -> 401 TOKEN_EXPIRED
        JwtService expiredIssuer = new JwtService(
                jwtProperties,
                Clock.fixed(Instant.now().minusSeconds(3600), ZoneOffset.UTC)
        );
        String expiredToken = expiredIssuer.generateAccessToken(new UserPrincipal(
                UUID.randomUUID(),
                "exp@testpilot.local",
                "expired_user",
                "hash",
                true,
                Set.of(RoleName.QA_ENGINEER)
        ));
        given()
                .header("Authorization", "Bearer " + expiredToken)
                .when()
                .get("/api/v1/auth/me")
                .then()
                .statusCode(401)
                .body("code", equalTo("TOKEN_EXPIRED"));
    }

    @Test
    void rbac_adminCanManageUsersAndNonAdminIsForbidden() {
        User admin = createUser("admin@testpilot.local", "sysadmin", "AdminPass123!", RoleName.ADMIN);
        User dev = createUser("dev@testpilot.local", "devuser", "DevPass123!", RoleName.DEVELOPER);

        String adminToken = loginAndGetToken("sysadmin", "AdminPass123!");
        String devToken = loginAndGetToken("devuser", "DevPass123!");

        // Non-admin listing users -> 403
        given()
                .header("Authorization", "Bearer " + devToken)
                .when()
                .get("/api/v1/users")
                .then()
                .statusCode(403);

        // Non-admin reading another user -> 403
        given()
                .header("Authorization", "Bearer " + devToken)
                .when()
                .get("/api/v1/users/" + admin.getId())
                .then()
                .statusCode(403);

        // Non-admin reading self -> 200
        given()
                .header("Authorization", "Bearer " + devToken)
                .when()
                .get("/api/v1/users/" + dev.getId())
                .then()
                .statusCode(200)
                .body("username", equalTo("devuser"));

        // Admin lists users -> 200
        given()
                .header("Authorization", "Bearer " + adminToken)
                .queryParam("search", "dev")
                .when()
                .get("/api/v1/users")
                .then()
                .statusCode(200)
                .body("totalElements", equalTo(1))
                .body("content[0].username", equalTo("devuser"));

        // Admin updates roles -> 200
        given()
                .header("Authorization", "Bearer " + adminToken)
                .contentType(ContentType.JSON)
                .body(Map.of("roles", Set.of("DEVELOPER", "QA_ENGINEER")))
                .when()
                .patch("/api/v1/users/" + dev.getId() + "/roles")
                .then()
                .statusCode(200)
                .body("roles.size()", equalTo(2));

        // Admin disables developer -> subsequent /me fails with 401
        given()
                .header("Authorization", "Bearer " + adminToken)
                .contentType(ContentType.JSON)
                .body(Map.of("enabled", false))
                .when()
                .patch("/api/v1/users/" + dev.getId() + "/status")
                .then()
                .statusCode(200)
                .body("enabled", equalTo(false));

        given()
                .header("Authorization", "Bearer " + devToken)
                .when()
                .get("/api/v1/auth/me")
                .then()
                .statusCode(401)
                .body("code", equalTo("ACCOUNT_DISABLED"));
    }

    @Test
    void publicEndpoints_healthAndOpenApiDocsLoad() {
        given()
                .when()
                .get("/actuator/health")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"));

        given()
                .when()
                .get("/v3/api-docs")
                .then()
                .statusCode(200)
                .body(containsString("TestPilot API"));
    }

    private User createUser(String email, String username, String rawPassword, RoleName roleName) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        User user = new User(email, username, passwordEncoder.encode(rawPassword), username);
        user.replaceRoles(Set.of(role));
        return userRepository.save(user);
    }

    private String loginAndGetToken(String identifier, String password) {
        return given()
                .contentType(ContentType.JSON)
                .body(Map.of("identifier", identifier, "password", password))
                .when()
                .post("/api/v1/auth/login")
                .then()
                .statusCode(200)
                .extract().jsonPath().getString("accessToken");
    }
}
