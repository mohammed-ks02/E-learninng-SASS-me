package com.school.smoke;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.school.core.constants.HeaderNames;
import com.school.core.util.IdGenerator;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class ScenarioMvpTest {
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper().findAndRegisterModules();
  private static final String REALM = "school-saas";
  private static final String TENANT_ID_ATTRIBUTE = "tenant_id";
  private static final String PROFILE_ID_ATTRIBUTE = "profile_id";
  private static final int AUDIT_PAGE_SIZE = 100;
  private static final int MVP_STEPS = 46;

  private final SmokeEnvironment env = SmokeEnvironment.fromEnvironment();
  private final SmokeSeed smokeSeed = SmokeSeed.load();
  private final HttpClient httpClient = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(10))
      .build();

  private String alphaAdminToken;
  private String scenarioCorrelationId;

  @Test
  void executesMvpScenarioAcrossGatewayAndValidatesAuditAndOutbox() throws Exception {
    scenarioCorrelationId = IdGenerator.ulid();
    waitForDemoPrerequisites();
    String keycloakAdminToken = retry(this::keycloakAdminToken, token -> token != null && !token.isBlank());
    ensureKeycloakUserProfileAttribute(keycloakAdminToken, TENANT_ID_ATTRIBUTE, "Tenant ID");
    ensureKeycloakUserProfileAttribute(keycloakAdminToken, PROFILE_ID_ATTRIBUTE, "Profile ID");
    String superAdminToken = realmToken("super@demo.com", env.demoUserPassword());
    alphaAdminToken = superAdminToken;

    assertGatewayHealth();
    assertLearningServiceHealthy();

    String betaSetupCorrelationId = IdGenerator.ulid();
    String unlinkedParentCorrelationId = IdGenerator.ulid();

    TenantRef alphaTenant = createTenant(
        superAdminToken,
        scenarioCorrelationId,
        "\u00C9cole Alpha",
        uniqueSlug("ecole-alpha")
    );
    TenantRef betaTenant = createTenant(
        superAdminToken,
        betaSetupCorrelationId,
        "Ecole Beta",
        uniqueSlug("ecole-beta")
    );

    ProvisionedUser alphaAdminUser = provisionUser(keycloakAdminToken, alphaTenant.id(), "SCHOOL_ADMIN", "alpha-admin");
    ProvisionedUser alphaTeacherUser = provisionUser(keycloakAdminToken, alphaTenant.id(), "TEACHER", "alpha-teacher");
    ProvisionedUser alphaParentUser = provisionUser(keycloakAdminToken, alphaTenant.id(), "PARENT", "alpha-parent");
    ProvisionedUser alphaAccountingUser =
        provisionUser(keycloakAdminToken, alphaTenant.id(), "ACCOUNTING", "alpha-accounting");
    ProvisionedUser alphaStudentUser = provisionUser(keycloakAdminToken, alphaTenant.id(), "STUDENT", "alpha-student");
    ProvisionedUser alphaOtherParentUser =
        provisionUser(keycloakAdminToken, alphaTenant.id(), "PARENT", "alpha-parent-other");
    ProvisionedUser betaAdminUser = provisionUser(keycloakAdminToken, betaTenant.id(), "SCHOOL_ADMIN", "beta-admin");
    ProvisionedUser betaParentUser = provisionUser(keycloakAdminToken, betaTenant.id(), "PARENT", "beta-parent");

    alphaAdminToken = realmToken(alphaAdminUser);
    String betaAdminToken = realmToken(betaAdminUser);

    putTenantSettings(alphaTenant.id(), alphaAdminToken, scenarioCorrelationId, Map.of(
        "attendance.alert.threshold", Integer.toString(smokeSeed.threshold()),
        "finance.currency.default", smokeSeed.feeCurrency()
    ));

    JsonNode academicYear = createAcademicYear(alphaAdminToken, scenarioCorrelationId);
    String academicYearId = requiredText(academicYear, "id");
    JsonNode level = createLevel(alphaAdminToken, scenarioCorrelationId, academicYearId);
    String levelId = requiredText(level, "id");
    JsonNode classGroup = createClassGroup(alphaAdminToken, scenarioCorrelationId, levelId);
    String classGroupId = requiredText(classGroup, "id");
    JsonNode subject = createSubject(alphaAdminToken, scenarioCorrelationId, academicYearId);
    String subjectId = requiredText(subject, "id");

    String alphaAdminProfileId = createProfileId(
        alphaAdminToken,
        scenarioCorrelationId,
        alphaAdminUser,
        "SCHOOL_ADMIN",
        "Alpha",
        "Admin"
    );
    JsonNode teacherProfile = createProfile(
        alphaAdminToken,
        scenarioCorrelationId,
        alphaTeacherUser.id(),
        "TEACHER",
        "Alpha",
        "Teacher",
        alphaTeacherUser.username()
    );
    String teacherProfileId = requiredText(teacherProfile, "id");
    syncKeycloakUserAttribute(keycloakAdminToken, alphaTeacherUser.id(), PROFILE_ID_ATTRIBUTE, teacherProfileId);

    JsonNode parentProfile = createProfile(
        alphaAdminToken,
        scenarioCorrelationId,
        alphaParentUser.id(),
        "PARENT",
        "Alpha",
        "Parent",
        alphaParentUser.username()
    );
    String parentProfileId = requiredText(parentProfile, "id");
    syncKeycloakUserAttribute(keycloakAdminToken, alphaParentUser.id(), PROFILE_ID_ATTRIBUTE, parentProfileId);

    JsonNode studentProfile = createProfile(
        alphaAdminToken,
        scenarioCorrelationId,
        alphaStudentUser.id(),
        "STUDENT",
        "Alpha",
        "Student",
        alphaStudentUser.username()
    );
    String studentProfileId = requiredText(studentProfile, "id");
    syncKeycloakUserAttribute(keycloakAdminToken, alphaStudentUser.id(), PROFILE_ID_ATTRIBUTE, studentProfileId);

    String alphaAccountingProfileId = createProfileId(
        alphaAdminToken,
        scenarioCorrelationId,
        alphaAccountingUser,
        "ACCOUNTING",
        "Alpha",
        "Accounting"
    );
    String alphaOtherParentProfileId = createProfileId(
        alphaAdminToken,
        unlinkedParentCorrelationId,
        alphaOtherParentUser,
        "PARENT",
        "Alpha",
        "Other Parent"
    );

    String betaAdminProfileId = createProfileId(
        betaAdminToken,
        betaSetupCorrelationId,
        betaAdminUser,
        "SCHOOL_ADMIN",
        "Beta",
        "Admin"
    );
    String betaParentProfileId = createProfileId(
        betaAdminToken,
        betaSetupCorrelationId,
        betaParentUser,
        "PARENT",
        "Beta",
        "Parent"
    );

    alphaAdminToken = realmToken(alphaAdminUser, alphaAdminProfileId);
    String alphaTeacherToken = realmToken(alphaTeacherUser, teacherProfileId);
    String alphaParentToken = realmToken(alphaParentUser, parentProfileId);
    String alphaAccountingToken = realmToken(alphaAccountingUser, alphaAccountingProfileId);
    String alphaOtherParentToken = realmToken(alphaOtherParentUser, alphaOtherParentProfileId);
    betaAdminToken = realmToken(betaAdminUser, betaAdminProfileId);
    String betaParentToken = realmToken(betaParentUser, betaParentProfileId);

    linkParentToChild(alphaAdminToken, scenarioCorrelationId, parentProfileId, studentProfileId);

    JsonNode admission = submitAdmission(
        alphaParentToken,
        scenarioCorrelationId,
        parentProfileId,
        academicYearId,
        levelId
    );
    String admissionId = requiredText(admission, "id");

    JsonNode approvedStudent = approveAdmission(
        alphaAdminToken,
        scenarioCorrelationId,
        admissionId,
        alphaStudentUser.id(),
        classGroupId
    );
    String studentId = requiredText(approvedStudent, "id");

    assignTeacher(alphaAdminToken, scenarioCorrelationId, teacherProfileId, classGroupId, subjectId, academicYearId);

    JsonNode attendanceSession = createAttendanceSession(
        alphaTeacherToken,
        scenarioCorrelationId,
        classGroupId,
        subjectId
    );
    String attendanceSessionId = requiredText(attendanceSession, "id");

    bulkMarkAttendance(alphaTeacherToken, scenarioCorrelationId, attendanceSessionId, studentId);

    ApiResponse notificationsResponse = gateway(
        "GET",
        "/api/comm/v1/notifications?page=0&size=20",
        alphaAdminToken,
        scenarioCorrelationId,
        null,
        200
    );
    JsonNode notifications = notificationsResponse.body().path("content");
    assertThat(notifications.isArray()).isTrue();
    assertThat(findByField(notifications, "type", "ATTENDANCE_ALERT")).isPresent();

    JsonNode assessment = createAssessment(
        alphaTeacherToken,
        scenarioCorrelationId,
        academicYearId,
        classGroupId,
        subjectId
    );
    String assessmentId = requiredText(assessment, "id");
    JsonNode grades = upsertGrade(alphaTeacherToken, scenarioCorrelationId, assessmentId, studentProfileId);
    assertThat(grades.isArray()).isTrue();
    assertThat(grades).hasSize(1);
    assertThat(requiredText(grades.get(0), "studentId")).isEqualTo(studentProfileId);
    JsonNode publishedAssessment = publishAssessment(alphaTeacherToken, scenarioCorrelationId, assessmentId);
    assertThat(publishedAssessment.path("published").asBoolean()).isTrue();

    JsonNode reportCard = generateReportCard(
        alphaAdminToken,
        scenarioCorrelationId,
        studentProfileId,
        academicYearId
    );
    String reportCardId = requiredText(reportCard, "id");
    String reportCardMediaId = requiredText(reportCard, "pdfMediaId");
    assertThat(requiredText(reportCard, "studentId")).isEqualTo(studentProfileId);
    assertThat(reportCard.path("overallAverage").decimalValue()).isEqualByComparingTo("16.00");
    JsonNode publishedReportCard = publishReportCard(alphaAdminToken, scenarioCorrelationId, reportCardId);
    assertThat(publishedReportCard.path("published").asBoolean()).isTrue();

    ApiResponse parentReportCardsResponse = gateway(
        "GET",
        "/api/learning/v1/report-cards?studentId=" + urlEncode(studentProfileId) + "&page=0&size=20",
        alphaParentToken,
        scenarioCorrelationId,
        null,
        200
    );
    JsonNode parentReportCards = parentReportCardsResponse.body().path("content");
    assertThat(parentReportCards.isArray()).isTrue();
    assertThat(findByField(parentReportCards, "id", reportCardId)).isPresent();
    assertThat(parentReportCards).allMatch(entry -> studentProfileId.equals(requiredText(entry, "studentId")));

    ApiResponse parentReportCardPdf = gateway(
        "GET",
        "/api/learning/v1/report-cards/" + reportCardId + "/pdf",
        alphaParentToken,
        scenarioCorrelationId,
        null,
        200
    );
    assertThat(requiredText(parentReportCardPdf.body(), "reportCardId")).isEqualTo(reportCardId);
    assertThat(requiredText(parentReportCardPdf.body(), "mediaId")).isEqualTo(reportCardMediaId);
    assertPresignedPdfDownload(requiredText(parentReportCardPdf.body(), "url"), "report card PDF");
    assertMediaDownloadForbidden(alphaParentToken, scenarioCorrelationId, reportCardMediaId);

    ApiResponse otherParentReportCard = gateway(
        "GET",
        "/api/learning/v1/report-cards/" + reportCardId + "/pdf",
        alphaOtherParentToken,
        scenarioCorrelationId,
        null,
        403
    );
    assertThat(requiredText(otherParentReportCard.body(), "code")).isEqualTo("FORBIDDEN");

    ApiResponse crossTenantReportCard = gateway(
        "GET",
        "/api/learning/v1/report-cards/" + reportCardId + "/pdf",
        betaParentToken,
        betaSetupCorrelationId,
        null,
        404
    );
    assertThat(requiredText(crossTenantReportCard.body(), "code")).isEqualTo("NOT_FOUND");

    ApiResponse auditResponse = retryGateway(
        () -> gateway(
            "GET",
            "/api/audit/v1/audit-logs?correlationId=" + urlEncode(scenarioCorrelationId) + "&page=0&size="
                + AUDIT_PAGE_SIZE,
            alphaAdminToken,
            scenarioCorrelationId,
            null,
            200
        ),
        response -> response.body().path("content").isArray() && response.body().path("content").size() >= 18
    );
    JsonNode auditEntries = auditResponse.body().path("content");
    assertAuditActions(auditEntries, List.of(
        "TENANT_CREATED",
        "TENANT_SETTINGS_UPDATED",
        "ACADEMIC_YEAR_CREATED",
        "LEVEL_CREATED",
        "CLASS_GROUP_CREATED",
        "SUBJECT_CREATED",
        "PROFILE_CREATED",
        "PARENT_LINKED_TO_STUDENT",
        "AdmissionSubmitted",
        "ADMISSION_APPROVED",
        "TEACHER_ASSIGNED",
        "AttendanceSessionCreated",
        "AttendanceMarked",
        "AttendanceAlertTriggered",
        "ASSESSMENT_CREATED",
        "GRADE_PUBLISHED",
        "REPORT_CARD_GENERATED",
        "REPORT_CARD_PUBLISHED",
        "MEDIA_UPLOAD_REQUESTED",
        "MEDIA_UPLOAD_CONFIRMED"
    ));
    assertThat(auditEntries).allMatch(entry -> scenarioCorrelationId.equals(requiredText(entry, "correlationId")));

    JsonNode feePlan = createFeePlan(alphaAdminToken, scenarioCorrelationId, academicYearId);
    String feePlanId = requiredText(feePlan, "id");

    JsonNode invoice = generateInvoice(
        alphaAdminToken,
        scenarioCorrelationId,
        studentId,
        parentProfileId,
        feePlanId
    );
    String invoiceId = requiredText(invoice, "id");
    assertThat(requiredText(invoice, "status")).isEqualTo("ISSUED");

    JsonNode payment = recordPayment(alphaAccountingToken, scenarioCorrelationId, invoiceId);
    String paymentId = requiredText(payment, "id");
    assertThat(requiredText(payment, "invoiceId")).isEqualTo(invoiceId);

    JsonNode paidInvoice = gateway(
        "GET",
        "/api/finance/v1/invoices/" + invoiceId,
        alphaParentToken,
        scenarioCorrelationId,
        null,
        200
    ).body();
    assertThat(requiredText(paidInvoice, "status")).isEqualTo("PAID");

    JsonNode paymentWithReceipt = waitForReceipt(alphaAccountingToken, scenarioCorrelationId, invoiceId, paymentId);
    String receiptMediaId = requiredText(paymentWithReceipt, "receiptMediaId");
    assertThat(requiredText(paymentWithReceipt, "invoiceId")).isEqualTo(invoiceId);
    assertThat(requiredText(paymentWithReceipt, "receiptGeneratedAt")).isNotBlank();

    ApiResponse accountingReceiptDownload = gateway(
        "GET",
        "/api/comm/v1/media/" + receiptMediaId + "/presign-download",
        alphaAccountingToken,
        scenarioCorrelationId,
        null,
        200
    );
    assertThat(requiredText(accountingReceiptDownload.body(), "mediaId")).isEqualTo(receiptMediaId);
    assertPresignedPdfDownload(requiredText(accountingReceiptDownload.body(), "url"), "receipt PDF");
    assertMediaDownloadForbidden(alphaParentToken, scenarioCorrelationId, receiptMediaId);

    ApiResponse parentInvoicesResponse = gateway(
        "GET",
        "/api/finance/v1/invoices?page=0&size=20",
        alphaParentToken,
        scenarioCorrelationId,
        null,
        200
    );
    JsonNode parentInvoices = parentInvoicesResponse.body().path("content");
    assertThat(parentInvoices.isArray()).isTrue();
    assertThat(findByField(parentInvoices, "id", invoiceId)).isPresent();
    assertThat(parentInvoices).allMatch(entry -> parentProfileId.equals(requiredText(entry, "parentId")));

    ApiResponse otherParentInvoice = gateway(
        "GET",
        "/api/finance/v1/invoices/" + invoiceId,
        alphaOtherParentToken,
        scenarioCorrelationId,
        null,
        403
    );
    assertThat(requiredText(otherParentInvoice.body(), "code")).isEqualTo("FORBIDDEN");

    ApiResponse finalAuditResponse = retryGateway(
        () -> gateway(
            "GET",
            "/api/audit/v1/audit-logs?correlationId=" + urlEncode(scenarioCorrelationId) + "&page=0&size="
                + AUDIT_PAGE_SIZE,
            alphaAdminToken,
            scenarioCorrelationId,
            null,
            200
        ),
        response -> response.body().path("content").isArray() && response.body().path("content").size() >= 24
    );
    JsonNode finalAuditEntries = finalAuditResponse.body().path("content");
    assertAuditActions(finalAuditEntries, List.of(
        "TENANT_CREATED",
        "TENANT_SETTINGS_UPDATED",
        "ACADEMIC_YEAR_CREATED",
        "LEVEL_CREATED",
        "CLASS_GROUP_CREATED",
        "SUBJECT_CREATED",
        "PROFILE_CREATED",
        "PARENT_LINKED_TO_STUDENT",
        "AdmissionSubmitted",
        "ADMISSION_APPROVED",
        "TEACHER_ASSIGNED",
        "AttendanceSessionCreated",
        "AttendanceMarked",
        "AttendanceAlertTriggered",
        "ASSESSMENT_CREATED",
        "GRADE_PUBLISHED",
        "REPORT_CARD_GENERATED",
        "REPORT_CARD_PUBLISHED",
        "MEDIA_UPLOAD_REQUESTED",
        "MEDIA_UPLOAD_CONFIRMED",
        "FEE_PLAN_CREATED",
        "INVOICE_ISSUED",
        "PAYMENT_RECORDED",
        "RECEIPT_GENERATED",
        "MEDIA_UPLOAD_INTERNAL"
    ));
    assertThat(finalAuditEntries).allMatch(entry -> scenarioCorrelationId.equals(requiredText(entry, "correlationId")));

    String otherAdmissionId = requiredText(
        submitAdmission(
            alphaOtherParentToken,
            unlinkedParentCorrelationId,
            alphaOtherParentProfileId,
            academicYearId,
            levelId
        ),
        "id"
    );
    ApiResponse parentForbiddenAdmission = gateway(
        "GET",
        "/api/sis/v1/admissions/" + otherAdmissionId,
        alphaParentToken,
        unlinkedParentCorrelationId,
        null,
        403
    );
    assertThat(requiredText(parentForbiddenAdmission.body(), "code")).isEqualTo("FORBIDDEN");

    String betaFeePlanId = requiredText(createFeePlan(betaAdminToken, betaSetupCorrelationId, academicYearId), "id");
    String betaInvoiceId = requiredText(
        generateInvoice(
            betaAdminToken,
            betaSetupCorrelationId,
            IdGenerator.ulid(),
            betaParentProfileId,
            betaFeePlanId
        ),
        "id"
    );
    ApiResponse crossTenantInvoice = gateway(
        "GET",
        "/api/finance/v1/invoices/" + betaInvoiceId,
        alphaParentToken,
        IdGenerator.ulid(),
        null,
        403,
        404
    );
    assertThat(requiredText(crossTenantInvoice.body(), "code")).isIn("FORBIDDEN", "NOT_FOUND");

    assertOutbox("tenant_db", alphaTenant.id(), scenarioCorrelationId, List.of(
        "TENANT_CREATED",
        "TENANT_SETTINGS_UPDATED",
        "ACADEMIC_YEAR_CREATED",
        "LEVEL_CREATED",
        "CLASS_GROUP_CREATED",
        "SUBJECT_CREATED"
    ));
    assertOutbox("people_db", alphaTenant.id(), scenarioCorrelationId, List.of(
        "PROFILE_CREATED",
        "PARENT_LINKED_TO_STUDENT",
        "TEACHER_ASSIGNED"
    ));
    assertOutbox("sis_db", alphaTenant.id(), scenarioCorrelationId, List.of(
        "AdmissionSubmitted",
        "AdmissionStatusChanged",
        "StudentCreated",
        "ADMISSION_APPROVED",
        "AttendanceSessionCreated",
        "AttendanceMarked",
        "AttendanceAlertTriggered"
    ));
    assertOutbox("learning_db", alphaTenant.id(), scenarioCorrelationId, List.of(
        "AssessmentCreated",
        "GradesUpserted",
        "GradePublished",
        "ReportCardGenerated",
        "ReportCardPublished"
    ));
    assertOutbox("finance_db", alphaTenant.id(), scenarioCorrelationId, List.of(
        "FeePlanCreated",
        "InvoiceIssued",
        "PaymentReceived",
        "ReceiptGenerated"
    ));
    assertOutbox("comm_db", alphaTenant.id(), scenarioCorrelationId, List.of(
        "MEDIA_UPLOAD_REQUESTED",
        "MEDIA_UPLOAD_CONFIRMED",
        "MEDIA_UPLOAD_INTERNAL"
    ));

    System.out.println("MVP scenario completed in " + MVP_STEPS + " steps, all assertions passed");
  }

  private void assertGatewayHealth() throws Exception {
    ApiResponse response = gateway("GET", "/actuator/health", null, IdGenerator.ulid(), null, 200);
    assertThat(requiredText(response.body(), "status")).isEqualTo("UP");
  }

  private void assertLearningServiceHealthy() throws Exception {
    ApiResponse response = gateway(
        "GET",
        "/api/learning/v1/actuator/health",
        alphaAdminToken,
        scenarioCorrelationId,
        null,
        200
    );
    assertThat(requiredText(response.body(), "status")).isEqualTo("UP");
  }

  private void waitForDemoPrerequisites() throws Exception {
    waitForHttpOk(
        "gateway",
        env.gatewayBaseUrl() + "/actuator/health",
        "Start the gateway first or override SMOKE_GATEWAY_BASE_URL."
    );
    waitForHttpOk(
        "keycloak",
        env.keycloakBaseUrl() + "/realms/" + REALM + "/.well-known/openid-configuration",
        "Start Keycloak first or override SMOKE_KEYCLOAK_BASE_URL."
    );
    waitForDatabaseReady();
  }

  private void waitForHttpOk(String name, String url, String hint) throws Exception {
    try {
      retry(
          () -> {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
            return httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
          },
          status -> status == 200
      );
    } catch (Exception ex) {
      throw new IllegalStateException(
          "Smoke precondition failed: " + name + " is not reachable at " + url + ". " + hint,
          ex
      );
    }
  }

  private void waitForDatabaseReady() throws Exception {
    try {
      retry(
          () -> {
            try (Connection connection = databaseConnection("postgres")) {
              return connection.isValid(5);
            }
          },
          Boolean.TRUE::equals
      );
    } catch (Exception ex) {
      throw new IllegalStateException(
          "Smoke precondition failed: PostgreSQL is not reachable on " + env.postgresHost() + ":" + env.postgresPort()
              + ". Start infra first or override SMOKE_POSTGRES_HOST/SMOKE_POSTGRES_PORT.",
          ex
      );
    }
  }

  private String keycloakAdminToken() throws Exception {
    return tokenRequest(
        env.keycloakBaseUrl() + "/realms/master/protocol/openid-connect/token",
        Map.of(
            "grant_type", "password",
            "client_id", "admin-cli",
            "username", env.keycloakAdminUser(),
            "password", env.keycloakAdminPassword()
        )
    );
  }

  private String realmToken(String username, String password) throws Exception {
    return retry(
        () -> tokenRequest(
            env.keycloakBaseUrl() + "/realms/" + REALM + "/protocol/openid-connect/token",
            Map.of(
                "grant_type", "password",
                "client_id", "school-web",
                "username", username,
                "password", password
            )
        ),
        token -> token != null && !token.isBlank()
    );
  }

  private String realmToken(ProvisionedUser user) throws Exception {
    String token = realmToken(user.username(), env.demoUserPassword());
    JsonNode claims = decodeJwtPayload(token);
    assertThat(requiredText(claims, TENANT_ID_ATTRIBUTE)).isEqualTo(user.tenantId());
    return token;
  }

  private String realmToken(ProvisionedUser user, String expectedProfileId) throws Exception {
    String token = realmToken(user);
    JsonNode claims = decodeJwtPayload(token);
    assertThat(requiredText(claims, PROFILE_ID_ATTRIBUTE)).isEqualTo(expectedProfileId);
    return token;
  }

  private String tokenRequest(String url, Map<String, String> formValues) throws Exception {
    String form = formValues.entrySet().stream()
        .map(entry -> urlEncode(entry.getKey()) + "=" + urlEncode(entry.getValue()))
        .reduce((left, right) -> left + "&" + right)
        .orElse("");

    HttpRequest request = HttpRequest.newBuilder(URI.create(url))
        .timeout(Duration.ofSeconds(20))
        .header("Content-Type", "application/x-www-form-urlencoded")
        .POST(HttpRequest.BodyPublishers.ofString(form))
        .build();
    HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    if (response.statusCode() != 200) {
      throw new IllegalStateException("Token request failed: " + response.statusCode() + " -> " + response.body());
    }
    return requiredText(parseJson(response.body()), "access_token");
  }

  private TenantRef createTenant(String token, String correlationId, String name, String slug) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("name", name);
    body.put("slug", slug);
    body.put("plan", "PRO");
    body.put("contactEmail", slug + "@demo.local");
    ApiResponse response = gateway("POST", "/api/tenant/v1/tenants", token, correlationId, body, 201);
    return new TenantRef(requiredText(response.body(), "id"), requiredText(response.body(), "slug"));
  }

  private void putTenantSettings(String tenantId, String token, String correlationId, Map<String, String> settings)
      throws Exception {
    ArrayNode array = OBJECT_MAPPER.createArrayNode();
    settings.forEach((key, value) -> {
      ObjectNode setting = OBJECT_MAPPER.createObjectNode();
      setting.put("key", key);
      setting.put("value", value);
      array.add(setting);
    });
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.set("settings", array);
    gateway("PUT", "/api/tenant/v1/tenants/" + tenantId + "/settings", token, correlationId, body, 200);
  }

  private JsonNode createAcademicYear(String token, String correlationId) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("name", "2025-2026");
    body.put("startDate", "2025-09-01");
    body.put("endDate", "2026-06-30");
    body.put("active", true);
    return gateway("POST", "/api/tenant/v1/academic-years", token, correlationId, body, 201).body();
  }

  private JsonNode createLevel(String token, String correlationId, String yearId) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("name", "Grade 1");
    body.put("orderIndex", 1);
    return gateway(
        "POST",
        "/api/tenant/v1/academic-years/" + yearId + "/levels",
        token,
        correlationId,
        body,
        201
    ).body();
  }

  private JsonNode createClassGroup(String token, String correlationId, String levelId) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("name", "1A");
    body.put("capacity", 30);
    body.put("room", "R-101");
    return gateway(
        "POST",
        "/api/tenant/v1/levels/" + levelId + "/classes",
        token,
        correlationId,
        body,
        201
    ).body();
  }

  private JsonNode createSubject(String token, String correlationId, String yearId) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("name", "Mathematics");
    body.put("code", "MATH");
    body.put("coefficient", 1.0);
    return gateway(
        "POST",
        "/api/tenant/v1/academic-years/" + yearId + "/subjects",
        token,
        correlationId,
        body,
        201
    ).body();
  }

  private JsonNode createProfile(
      String token,
      String correlationId,
      String keycloakUserId,
      String role,
      String firstName,
      String lastName,
      String email
  ) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("keycloakUserId", keycloakUserId);
    body.put("role", role);
    body.put("firstName", firstName);
    body.put("lastName", lastName);
    body.put("email", email);
    body.put("phone", "+212600000000");
    return gateway("POST", "/api/people/v1/profiles", token, correlationId, body, 201).body();
  }

  private void linkParentToChild(String token, String correlationId, String parentProfileId, String studentProfileId)
      throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("relationship", "FATHER");
    gateway(
        "POST",
        "/api/people/v1/parents/" + parentProfileId + "/children/" + studentProfileId,
        token,
        correlationId,
        body,
        201
    );
  }

  private JsonNode submitAdmission(
      String token,
      String correlationId,
      String parentUserId,
      String academicYearId,
      String levelId
  ) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("parentId", parentUserId);
    body.put("academicYearId", academicYearId);
    body.put("levelId", levelId);
    body.put("studentFirstName", "Yasmine");
    body.put("studentLastName", "Applicant");
    body.put("studentBirthDate", "2018-05-12");
    return gateway("POST", "/api/sis/v1/admissions", token, correlationId, body, 201).body();
  }

  private JsonNode approveAdmission(
      String token,
      String correlationId,
      String admissionId,
      String studentKeycloakUserId,
      String classGroupId
  ) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("keycloakUserId", studentKeycloakUserId);
    body.put("classGroupId", classGroupId);
    return gateway(
        "POST",
        "/api/sis/v1/admissions/" + admissionId + "/approve",
        token,
        correlationId,
        body,
        200
    ).body();
  }

  private void assignTeacher(
      String token,
      String correlationId,
      String teacherProfileId,
      String classGroupId,
      String subjectId,
      String academicYearId
  ) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("classGroupId", classGroupId);
    body.put("subjectId", subjectId);
    body.put("academicYearId", academicYearId);
    gateway(
        "POST",
        "/api/people/v1/teachers/" + teacherProfileId + "/assignments",
        token,
        correlationId,
        body,
        201
    );
  }

  private JsonNode createAttendanceSession(
      String token,
      String correlationId,
      String classGroupId,
      String subjectId
  ) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("classGroupId", classGroupId);
    body.put("subjectId", subjectId);
    body.put("sessionDate", LocalDate.now().toString());
    body.put("startTime", "08:00:00");
    body.put("endTime", "09:00:00");
    return gateway("POST", "/api/sis/v1/attendance/sessions", token, correlationId, body, 201).body();
  }

  private void bulkMarkAttendance(String token, String correlationId, String sessionId, String studentId) throws Exception {
    ObjectNode record = OBJECT_MAPPER.createObjectNode();
    record.put("studentId", studentId);
    record.put("status", "ABSENT");
    record.put("reason", "Demo threshold");

    ArrayNode records = OBJECT_MAPPER.createArrayNode();
    records.add(record);

    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.set("records", records);

    ApiResponse response = gateway(
        "POST",
        "/api/sis/v1/attendance/sessions/" + sessionId + "/records",
        token,
        correlationId,
        body,
        200
    );
    assertThat(response.body().isArray()).isTrue();
    assertThat(response.body()).hasSize(1);
  }

  private JsonNode createAssessment(
      String token,
      String correlationId,
      String academicYearId,
      String classGroupId,
      String subjectId
  ) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("academicYearId", academicYearId);
    body.put("classGroupId", classGroupId);
    body.put("subjectId", subjectId);
    body.put("title", "Mathematics term checkpoint");
    body.put("assessmentDate", LocalDate.now().toString());
    body.put("maxScore", new BigDecimal("20.00"));
    body.put("coefficient", new BigDecimal("1.00"));
    return gateway("POST", "/api/learning/v1/assessments", token, correlationId, body, 201).body();
  }

  private JsonNode upsertGrade(
      String token,
      String correlationId,
      String assessmentId,
      String studentId
  ) throws Exception {
    ObjectNode grade = OBJECT_MAPPER.createObjectNode();
    grade.put("studentId", studentId);
    grade.put("score", new BigDecimal("16.00"));
    grade.put("comment", "Smoke scenario grade");

    ArrayNode grades = OBJECT_MAPPER.createArrayNode();
    grades.add(grade);

    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.set("grades", grades);
    return gateway(
        "POST",
        "/api/learning/v1/assessments/" + assessmentId + "/grades/bulk",
        token,
        correlationId,
        body,
        200
    ).body();
  }

  private JsonNode publishAssessment(String token, String correlationId, String assessmentId) throws Exception {
    return gateway(
        "POST",
        "/api/learning/v1/assessments/" + assessmentId + "/publish",
        token,
        correlationId,
        null,
        200
    ).body();
  }

  private JsonNode generateReportCard(
      String token,
      String correlationId,
      String studentId,
      String academicYearId
  ) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("studentId", studentId);
    body.put("academicYearId", academicYearId);
    return gateway("POST", "/api/learning/v1/report-cards/generate", token, correlationId, body, 201).body();
  }

  private JsonNode publishReportCard(String token, String correlationId, String reportCardId) throws Exception {
    return gateway(
        "POST",
        "/api/learning/v1/report-cards/" + reportCardId + "/publish",
        token,
        correlationId,
        null,
        200
    ).body();
  }

  private JsonNode createFeePlan(String token, String correlationId, String academicYearId) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("academicYearId", academicYearId);
    body.put("name", "Registration");
    body.put("description", "Sprint 1 demo fee plan");
    body.put("amount", smokeSeed.feeAmount());
    body.put("currency", smokeSeed.feeCurrency());
    body.put("applicableTo", "ALL");
    body.put("dueDate", LocalDate.now().plusDays(15).toString());
    return gateway("POST", "/api/finance/v1/fee-plans", token, correlationId, body, 201).body();
  }

  private JsonNode generateInvoice(
      String token,
      String correlationId,
      String studentId,
      String parentUserId,
      String feePlanId
  ) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("studentId", studentId);
    body.put("feePlanId", feePlanId);
    body.put("parentId", parentUserId);
    return gateway("POST", "/api/finance/v1/invoices/generate", token, correlationId, body, 201).body();
  }

  private JsonNode recordPayment(String token, String correlationId, String invoiceId) throws Exception {
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("amount", smokeSeed.feeAmount());
    body.put("currency", smokeSeed.feeCurrency());
    body.put("method", "BANK_TRANSFER");
    body.put("reference", "DEMO-PAY-001");
    body.put("paidAt", Instant.now().toString());
    return gateway(
        "POST",
        "/api/finance/v1/invoices/" + invoiceId + "/payments",
        token,
        correlationId,
        body,
        201
    ).body();
  }

  private JsonNode waitForReceipt(String token, String correlationId, String invoiceId, String paymentId) throws Exception {
    ApiResponse response = retryGateway(
        () -> gateway(
            "GET",
            "/api/finance/v1/invoices/" + invoiceId + "/payments?page=0&size=20",
            token,
            correlationId,
            null,
            200
        ),
        candidate -> findByField(candidate.body().path("content"), "id", paymentId)
            .map(payment -> !payment.path("receiptMediaId").asText("").isBlank()
                && !payment.path("receiptGeneratedAt").asText("").isBlank())
            .orElse(false)
    );
    return findByField(response.body().path("content"), "id", paymentId)
        .orElseThrow(() -> new IllegalStateException("Payment " + paymentId + " not found after receipt polling"));
  }

  private void assertMediaDownloadForbidden(String token, String correlationId, String mediaId) throws Exception {
    ApiResponse response = gateway(
        "GET",
        "/api/comm/v1/media/" + mediaId + "/presign-download",
        token,
        correlationId,
        null,
        403
    );
    assertThat(requiredText(response.body(), "code")).isEqualTo("FORBIDDEN");
  }

  private void assertPresignedPdfDownload(String url, String label) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create(url))
        .timeout(Duration.ofSeconds(30))
        .GET()
        .build();
    HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
    assertThat(response.statusCode())
        .as(label + " presigned URL should download successfully")
        .isEqualTo(200);
    assertThat(response.body().length).as(label + " should not be empty").isGreaterThan(4);
    assertThat(new String(response.body(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
  }

  private String createProfileId(
      String token,
      String correlationId,
      ProvisionedUser user,
      String role,
      String firstName,
      String lastName
  ) throws Exception {
    String profileId = requiredText(
        createProfile(
            token,
            correlationId,
            user.id(),
            role,
            firstName,
            lastName,
            user.username()
        ),
        "id"
    );
    String keycloakAdminToken = retry(this::keycloakAdminToken, value -> value != null && !value.isBlank());
    syncKeycloakUserAttribute(keycloakAdminToken, user.id(), PROFILE_ID_ATTRIBUTE, profileId);
    return profileId;
  }

  private ProvisionedUser provisionUser(String adminToken, String tenantId, String role, String prefix) throws Exception {
    String username = uniqueUsername(prefix);
    ObjectNode body = OBJECT_MAPPER.createObjectNode();
    body.put("username", username);
    body.put("email", username);
    body.put("enabled", true);
    body.put("emailVerified", true);
    body.put("firstName", role);
    body.put("lastName", "Demo");

    ObjectNode attributes = OBJECT_MAPPER.createObjectNode();
    ArrayNode tenantValues = OBJECT_MAPPER.createArrayNode();
    tenantValues.add(tenantId);
    attributes.set(TENANT_ID_ATTRIBUTE, tenantValues);
    body.set("attributes", attributes);

    HttpResponse<String> createResponse = keycloakAdminRequest(
        "POST",
        "/admin/realms/" + REALM + "/users",
        adminToken,
        body,
        201
    );
    String location = createResponse.headers().firstValue("Location")
        .orElseThrow(() -> new IllegalStateException("Missing Keycloak user location header"));
    String userId = location.substring(location.lastIndexOf('/') + 1);

    ObjectNode credential = OBJECT_MAPPER.createObjectNode();
    credential.put("type", "password");
    credential.put("temporary", false);
    credential.put("value", env.demoUserPassword());
    keycloakAdminRequest(
        "PUT",
        "/admin/realms/" + REALM + "/users/" + userId + "/reset-password",
        adminToken,
        credential,
        204
    );

    JsonNode roleRepresentation = parseJson(
        keycloakAdminRequest(
            "GET",
            "/admin/realms/" + REALM + "/roles/" + role,
            adminToken,
            null,
            200
        ).body()
    );
    ArrayNode roles = OBJECT_MAPPER.createArrayNode();
    roles.add(roleRepresentation);
    keycloakAdminRequest(
        "POST",
        "/admin/realms/" + REALM + "/users/" + userId + "/role-mappings/realm",
        adminToken,
        roles,
        204
    );
    assertProvisionedUserAttribute(adminToken, userId, TENANT_ID_ATTRIBUTE, tenantId);

    return new ProvisionedUser(userId, username, role, tenantId);
  }

  private void ensureKeycloakUserProfileAttribute(String adminToken, String attributeName, String displayName)
      throws Exception {
    String profilePath = "/admin/realms/" + REALM + "/users/profile";
    JsonNode existingProfile = parseJson(
        keycloakAdminRequest("GET", profilePath, adminToken, null, 200).body()
    );
    if (findByField(existingProfile.path("attributes"), "name", attributeName).isPresent()) {
      return;
    }

    if (!existingProfile.isObject()) {
      throw new IllegalStateException("Unexpected Keycloak user profile payload: " + existingProfile);
    }

    ObjectNode updatedProfile = ((ObjectNode) existingProfile).deepCopy();
    JsonNode attributesNode = updatedProfile.path("attributes");
    if (!attributesNode.isArray()) {
      throw new IllegalStateException("Keycloak user profile is missing an attributes array: " + updatedProfile);
    }

    ((ArrayNode) attributesNode).add(keycloakUserProfileAttribute(attributeName, displayName));
    keycloakAdminRequest("PUT", profilePath, adminToken, updatedProfile, 200);
  }

  private ObjectNode keycloakUserProfileAttribute(String attributeName, String displayName) {
    ObjectNode attribute = OBJECT_MAPPER.createObjectNode();
    attribute.put("name", attributeName);
    attribute.put("displayName", displayName);
    attribute.put("group", "user-metadata");
    attribute.put("multivalued", false);

    ObjectNode validations = OBJECT_MAPPER.createObjectNode();
    ObjectNode length = OBJECT_MAPPER.createObjectNode();
    length.put("max", 26);
    validations.set("length", length);
    attribute.set("validations", validations);

    ObjectNode permissions = OBJECT_MAPPER.createObjectNode();
    ArrayNode view = OBJECT_MAPPER.createArrayNode();
    view.add("admin");
    permissions.set("view", view);
    ArrayNode edit = OBJECT_MAPPER.createArrayNode();
    edit.add("admin");
    permissions.set("edit", edit);
    attribute.set("permissions", permissions);
    return attribute;
  }

  private void syncKeycloakUserAttribute(String adminToken, String userId, String attributeName, String value)
      throws Exception {
    ObjectNode userRepresentation = (ObjectNode) parseJson(
        keycloakAdminRequest(
            "GET",
            "/admin/realms/" + REALM + "/users/" + userId,
            adminToken,
            null,
            200
        ).body()
    );

    ObjectNode attributes = userRepresentation.path("attributes").isObject()
        ? (ObjectNode) userRepresentation.path("attributes")
        : userRepresentation.putObject("attributes");
    ArrayNode values = OBJECT_MAPPER.createArrayNode();
    values.add(value);
    attributes.set(attributeName, values);

    keycloakAdminRequest(
        "PUT",
        "/admin/realms/" + REALM + "/users/" + userId,
        adminToken,
        userRepresentation,
        204
    );
    assertProvisionedUserAttribute(adminToken, userId, attributeName, value);
  }

  private void assertProvisionedUserAttribute(String adminToken, String userId, String attributeName, String expectedValue)
      throws Exception {
    JsonNode userRepresentation = parseJson(
        keycloakAdminRequest(
            "GET",
            "/admin/realms/" + REALM + "/users/" + userId,
            adminToken,
            null,
            200
        ).body()
    );
    JsonNode attributeValues = userRepresentation.path("attributes").path(attributeName);
    if (!attributeValues.isArray() || attributeValues.isEmpty() || !expectedValue.equals(attributeValues.get(0).asText())) {
      throw new IllegalStateException(
          "Provisioned Keycloak user is missing " + attributeName + "=" + expectedValue + ": " + userRepresentation
      );
    }
  }

  private HttpResponse<String> keycloakAdminRequest(
      String method,
      String path,
      String adminToken,
      JsonNode body,
      int expectedStatus
  ) throws Exception {
    HttpResponse<String> response = executeKeycloakAdminRequest(method, path, adminToken, body);
    if (response.statusCode() == 401) {
      String refreshedAdminToken = retry(this::keycloakAdminToken, token -> token != null && !token.isBlank());
      response = executeKeycloakAdminRequest(method, path, refreshedAdminToken, body);
    }
    if (response.statusCode() != expectedStatus) {
      throw new IllegalStateException(
          "Keycloak admin call failed for " + path + ": " + response.statusCode() + " -> " + response.body()
      );
    }
    return response;
  }

  private HttpResponse<String> executeKeycloakAdminRequest(
      String method,
      String path,
      String adminToken,
      JsonNode body
  ) throws Exception {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(env.keycloakBaseUrl() + path))
        .timeout(Duration.ofSeconds(20))
        .header("Authorization", "Bearer " + adminToken)
        .header("Accept", "application/json");
    if (body == null) {
      builder.method(method, HttpRequest.BodyPublishers.noBody());
    } else {
      builder.header("Content-Type", "application/json");
      builder.method(method, HttpRequest.BodyPublishers.ofString(OBJECT_MAPPER.writeValueAsString(body)));
    }
    return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  }

  private ApiResponse gateway(
      String method,
      String path,
      String token,
      String correlationId,
      JsonNode body,
      int... expectedStatuses
  ) throws Exception {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(env.gatewayBaseUrl() + path))
        .timeout(Duration.ofSeconds(30))
        .header("Accept", "application/json");
    if (correlationId != null) {
      builder.header(HeaderNames.CORRELATION_ID, correlationId);
    }
    if (token != null) {
      builder.header("Authorization", "Bearer " + token);
    }

    if (body == null) {
      builder.method(method, HttpRequest.BodyPublishers.noBody());
    } else {
      builder.header("Content-Type", "application/json");
      builder.method(method, HttpRequest.BodyPublishers.ofString(OBJECT_MAPPER.writeValueAsString(body)));
    }

    HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    Object[] expectedStatusValues = Arrays.stream(expectedStatuses).boxed().toArray();
    assertThat(response.statusCode()).isIn(expectedStatusValues);
    String responseCorrelationId = response.headers().firstValue(HeaderNames.CORRELATION_ID)
        .orElseThrow(() -> new IllegalStateException("Missing " + HeaderNames.CORRELATION_ID + " for " + path));
    if (correlationId != null) {
      assertThat(responseCorrelationId).isEqualTo(correlationId);
    }

    JsonNode parsedBody = parseResponseBody(response);
    return new ApiResponse(response.statusCode(), responseCorrelationId, parsedBody, response.body(), response.headers());
  }

  private ApiResponse retryGateway(CheckedSupplier<ApiResponse> supplier, java.util.function.Predicate<ApiResponse> done)
      throws Exception {
    return retry(supplier, done);
  }

  private void assertAuditActions(JsonNode auditEntries, List<String> expectedActions) {
    List<String> actual = new ArrayList<>();
    auditEntries.forEach(entry -> actual.add(requiredText(entry, "action")));
    assertThat(actual).containsAll(expectedActions);
  }

  private void assertOutbox(String database, String tenantId, String correlationId, List<String> expectedEventTypes)
      throws Exception {
    List<OutboxRow> rows = new ArrayList<>();
    try (Connection connection = databaseConnection(database);
         PreparedStatement statement = connection.prepareStatement(
             """
                 SELECT event_type, payload, tenant_id, status
                 FROM outbox_event
                 WHERE tenant_id = ?
                   AND payload LIKE ?
                 ORDER BY created_at ASC, id ASC
                 """
         )) {
      statement.setString(1, tenantId);
      statement.setString(2, "%" + correlationId + "%");
      try (ResultSet resultSet = statement.executeQuery()) {
        while (resultSet.next()) {
          rows.add(new OutboxRow(
              resultSet.getString("event_type"),
              resultSet.getString("payload"),
              resultSet.getString("tenant_id"),
              resultSet.getString("status")
          ));
        }
      }
    }

    assertThat(rows).isNotEmpty();
    assertThat(rows.stream().map(OutboxRow::eventType).toList()).containsAll(expectedEventTypes);
    for (OutboxRow row : rows) {
      assertThat(row.tenantId()).isEqualTo(tenantId);
      assertThat(row.status()).isIn("PENDING", "PUBLISHED");
      JsonNode payload = OBJECT_MAPPER.readTree(row.payload());
      assertThat(payload.path("correlationId").asText()).isEqualTo(correlationId);
    }
  }

  private Connection databaseConnection(String database) throws SQLException {
    String url = "jdbc:postgresql://" + env.postgresHost() + ":" + env.postgresPort() + "/" + database;
    return DriverManager.getConnection(url, env.postgresUser(), env.postgresPassword());
  }

  private JsonNode parseResponseBody(HttpResponse<String> response) throws IOException {
    String body = response.body();
    if (body == null || body.isBlank()) {
      return OBJECT_MAPPER.nullNode();
    }
    return parseJson(body);
  }

  private JsonNode parseJson(String value) throws IOException {
    return OBJECT_MAPPER.readTree(value);
  }

  private JsonNode decodeJwtPayload(String token) throws IOException {
    String[] sections = token.split("\\.");
    if (sections.length != 3) {
      throw new IllegalStateException("Unexpected JWT format");
    }
    String payload = sections[1];
    int padding = (4 - payload.length() % 4) % 4;
    if (padding > 0) {
      payload += "=".repeat(padding);
    }
    byte[] decodedPayload = Base64.getUrlDecoder().decode(payload);
    return parseJson(new String(decodedPayload, StandardCharsets.UTF_8));
  }

  private Optional<JsonNode> findByField(JsonNode arrayNode, String field, String expectedValue) {
    if (!arrayNode.isArray()) {
      return Optional.empty();
    }
    for (JsonNode entry : arrayNode) {
      if (expectedValue.equals(requiredText(entry, field))) {
        return Optional.of(entry);
      }
    }
    return Optional.empty();
  }

  private String requiredText(JsonNode node, String field) {
    JsonNode value = node.path(field);
    if (value.isMissingNode() || value.isNull() || value.asText().isBlank()) {
      throw new IllegalStateException("Missing field '" + field + "' in " + node);
    }
    return value.asText();
  }

  private String uniqueSlug(String prefix) {
    return prefix + "-" + IdGenerator.ulid().substring(20).toLowerCase(Locale.ROOT);
  }

  private String uniqueUsername(String prefix) {
    return prefix + "-" + IdGenerator.ulid().substring(18).toLowerCase(Locale.ROOT) + "@demo.local";
  }

  private String urlEncode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private <T> T retry(CheckedSupplier<T> supplier, java.util.function.Predicate<T> done) throws Exception {
    Exception lastException = null;
    for (int attempt = 1; attempt <= 10; attempt++) {
      try {
        T value = supplier.get();
        if (done.test(value)) {
          return value;
        }
      } catch (Exception ex) {
        lastException = ex;
      }
      TimeUnit.SECONDS.sleep(2);
    }
    if (lastException != null) {
      throw lastException;
    }
    throw new IllegalStateException("Retry attempts exhausted");
  }

  @FunctionalInterface
  private interface CheckedSupplier<T> {
    T get() throws Exception;
  }

  private record ApiResponse(
      int status,
      String correlationId,
      JsonNode body,
      String rawBody,
      HttpHeaders headers
  ) {
  }

  private record ProvisionedUser(String id, String username, String role, String tenantId) {
  }

  private record TenantRef(String id, String slug) {
  }

  private record OutboxRow(String eventType, String payload, String tenantId, String status) {
  }

  private record SmokeEnvironment(
      String gatewayBaseUrl,
      String keycloakBaseUrl,
      String keycloakAdminUser,
      String keycloakAdminPassword,
      String demoUserPassword,
      String postgresHost,
      int postgresPort,
      String postgresUser,
      String postgresPassword
  ) {
    private static SmokeEnvironment fromEnvironment() {
      Properties repoEnv = loadRepoEnv();
      return new SmokeEnvironment(
          env("SMOKE_GATEWAY_BASE_URL", repoEnv, "http://localhost:" + env("GATEWAY_PORT", repoEnv, "8090")),
          resolveKeycloakBaseUrl(repoEnv),
          env("KEYCLOAK_ADMIN", repoEnv, "admin"),
          required("KEYCLOAK_ADMIN_PASSWORD", env("KEYCLOAK_ADMIN_PASSWORD", repoEnv, null)),
          required("DEMO_USER_PASSWORD", env("DEMO_USER_PASSWORD", repoEnv, null)),
          env("SMOKE_POSTGRES_HOST", repoEnv, env("DB_HOST", repoEnv, "127.0.0.1")),
          Integer.parseInt(env("SMOKE_POSTGRES_PORT", repoEnv, env("DB_PORT", repoEnv, env("POSTGRES_PORT", repoEnv, "15432")))),
          env("SMOKE_POSTGRES_USER", repoEnv, env("DB_USER", repoEnv, env("POSTGRES_USER", repoEnv, "school"))),
          required(
              "SMOKE_POSTGRES_PASSWORD or DB_PASS or POSTGRES_PASSWORD",
              env("SMOKE_POSTGRES_PASSWORD", repoEnv, env("DB_PASS", repoEnv, env("POSTGRES_PASSWORD", repoEnv, null)))
          )
      );
    }

    private static String resolveKeycloakBaseUrl(Properties repoEnv) {
      String explicitBaseUrl = env("SMOKE_KEYCLOAK_BASE_URL", repoEnv, null);
      if (explicitBaseUrl != null && !explicitBaseUrl.isBlank()) {
        return explicitBaseUrl;
      }

      String issuerUri = env(
          "KEYCLOAK_ISSUER_URI",
          repoEnv,
          "http://localhost:" + env("KEYCLOAK_PORT", repoEnv, "8080") + "/realms/" + REALM
      );
      URI issuer = URI.create(issuerUri);
      int port = issuer.getPort();
      return issuer.getScheme() + "://" + issuer.getHost() + (port >= 0 ? ":" + port : "");
    }

    private static String env(String name, Properties repoEnv, String defaultValue) {
      String systemValue = System.getProperty(name);
      if (systemValue != null && !systemValue.isBlank()) {
        return systemValue;
      }
      String environmentValue = System.getenv(name);
      if (environmentValue != null && !environmentValue.isBlank()) {
        return environmentValue;
      }
      String repoValue = repoEnv.getProperty(name);
      if (repoValue != null && !repoValue.isBlank()) {
        return repoValue;
      }
      return defaultValue;
    }

    private static String required(String name, String value) {
      if (value == null || value.isBlank()) {
        throw new IllegalStateException(
            name + " is required for smoke tests. Generate infra/.env with infra/scripts/generate-dev-env.sh."
        );
      }
      return value;
    }

    private static Properties loadRepoEnv() {
      Properties repoEnv = new Properties();
      Path repoRoot = findRepoRoot();
      if (repoRoot == null) {
        return repoEnv;
      }
      loadEnvFile(repoEnv, repoRoot.resolve("infra").resolve(".env.example"));
      loadEnvFile(repoEnv, repoRoot.resolve("infra").resolve(".env"));
      return repoEnv;
    }

    private static Path findRepoRoot() {
      Path current = Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
      while (current != null) {
        if (Files.exists(current.resolve("pom.xml")) && Files.isDirectory(current.resolve("infra"))) {
          return current;
        }
        current = current.getParent();
      }
      return null;
    }

    private static void loadEnvFile(Properties repoEnv, Path envFile) {
      if (!Files.exists(envFile)) {
        return;
      }
      try {
        for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
          String trimmed = line.trim();
          if (trimmed.isBlank() || trimmed.startsWith("#")) {
            continue;
          }
          String[] parts = trimmed.split("=", 2);
          if (parts.length != 2) {
            continue;
          }
          String name = parts[0].trim();
          String value = parts[1].trim();
          if (!name.isBlank()) {
            repoEnv.setProperty(name, value);
          }
        }
      } catch (IOException ex) {
        throw new IllegalStateException("Unable to load " + envFile, ex);
      }
    }
  }

  private record SmokeSeed(
      int threshold,
      BigDecimal feeAmount,
      String feeCurrency
  ) {
    private static SmokeSeed load() {
      Properties properties = new Properties();
      try (InputStream inputStream = ScenarioMvpTest.class.getClassLoader().getResourceAsStream("smoke-seed.properties")) {
        if (inputStream != null) {
          properties.load(inputStream);
        }
      } catch (IOException ex) {
        throw new IllegalStateException("Unable to load smoke-seed.properties", ex);
      }

      int threshold = Integer.parseInt(properties.getProperty("smoke.scenario.threshold", "1"));
      BigDecimal feeAmount = new BigDecimal(properties.getProperty("smoke.scenario.fee.amount", "1200.00"));
      String feeCurrency = properties.getProperty("smoke.scenario.fee.currency", "MAD").trim().toUpperCase(Locale.ROOT);
      return new SmokeSeed(threshold, feeAmount, feeCurrency);
    }
  }
}
