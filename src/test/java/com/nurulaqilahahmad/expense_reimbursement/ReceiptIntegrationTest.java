package com.nurulaqilahahmad.expense_reimbursement;

import com.jayway.jsonpath.JsonPath;
import com.nurulaqilahahmad.expense_reimbursement.entity.AppUser;
import com.nurulaqilahahmad.expense_reimbursement.entity.EnumUserRole;
import com.nurulaqilahahmad.expense_reimbursement.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the receipt endpoints against a real database and an S3-compatible server. */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class ReceiptIntegrationTest {

    private static final String BUCKET = "test-receipts";
    private static final byte[] PDF = "%PDF-1.7 test receipt".getBytes(StandardCharsets.US_ASCII);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Container
    static GenericContainer<?> s3 = new GenericContainer<>("adobe/s3mock:4.7.0")
            .withExposedPorts(9090)
            .waitingFor(Wait.forHttp("/favicon.ico").forPort(9090));

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) {
        // Placeholder credentials: the S3 mock accepts any value
        System.setProperty("aws.accessKeyId", "test");
        System.setProperty("aws.secretAccessKey", "test");

        registry.add("app.storage.bucket", () -> BUCKET);
        registry.add("app.storage.endpoint", () -> "http://" + s3.getHost() + ":" + s3.getMappedPort(9090));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private S3Client s3Client;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @LocalServerPort
    private int port;

    private String owner;
    private String claimId;
    private String itemId;

    @BeforeEach
    void setUp() throws Exception {
        if (s3Client.listBuckets().buckets().stream().noneMatch(bucket -> bucket.name().equals(BUCKET))) {
            s3Client.createBucket(request -> request.bucket(BUCKET));
        }

        owner = createEmployee();

        String claim = mockMvc.perform(post("/api/claims").with(employee(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(claimBody(itemBody(null, "Taxi"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        claimId = JsonPath.read(claim, "$.id");
        itemId = JsonPath.read(claim, "$.items[0].id");
    }

    @Test
    void uploadedReceipt_isStoredListedAndOpenable() throws Exception {
        String receiptId = uploadReceipt("../resit teksi é.pdf");
        uploadReceipt("second.pdf");

        getClaim()
                .andExpect(jsonPath("$.items[0].receipts.length()").value(2))
                .andExpect(jsonPath("$.items[0].receipts[0].id").value(receiptId))
                .andExpect(jsonPath("$.items[0].receipts[0].filename").value("resit teksi é.pdf"));

        String body = mockMvc.perform(get("/api/receipts/{id}/url", receiptId).with(employee(owner)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        HttpResponse<byte[]> file = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(JsonPath.read(body, "$.url"))).build(),
                HttpResponse.BodyHandlers.ofByteArray()
        );

        assertEquals(200, file.statusCode());
        assertArrayEquals(PDF, file.body());
        assertEquals("application/pdf", file.headers().firstValue("Content-Type").orElseThrow());
    }

    @Test
    void upload_whenContentIsNotAReceiptType_isRejectedEvenIfNamedPdf() throws Exception {
        upload(owner, "fake.pdf", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Receipts must be JPG, PNG or PDF files"));

        assertEquals(0, storedFiles());
    }

    @Test
    void upload_whenFileIsTooLarge_returns413() throws Exception {
        when(jwtDecoder.decode(anyString())).thenReturn(Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(owner)
                .claim("preferred_username", "employee")
                .claim("resource_access", Map.of("expense-reimbursement-api", Map.of("roles", List.of("EMPLOYEE"))))
                .build());

        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes("--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"big.pdf\"\r\n\r\n%PDF-"
                .getBytes(StandardCharsets.US_ASCII));
        body.writeBytes(new byte[12 * 1024 * 1024]);
        body.writeBytes("\r\n--b--\r\n".getBytes(StandardCharsets.US_ASCII));

        HttpResponse<String> response = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port
                                + "/api/claims/" + claimId + "/items/" + itemId + "/receipts"))
                        .header("Authorization", "Bearer token")
                        .header("Content-Type", "multipart/form-data; boundary=b")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(413, response.statusCode());
        assertEquals("The file is too large", JsonPath.read(response.body(), "$.message"));
    }

    @Test
    void otherEmployee_cannotUploadOpenOrDeleteReceiptsOrTheClaim() throws Exception {
        String receiptId = uploadReceipt("receipt.pdf");
        String other = createEmployee();

        upload(other, "receipt.pdf", PDF).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/receipts/{id}/url", receiptId).with(employee(other))).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/receipts/{id}", receiptId).with(employee(other))).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/claims/{id}", claimId).with(employee(other))).andExpect(status().isNotFound());

        assertEquals(1, storedFiles());
    }

    @Test
    void reviewer_canOpenReceiptsOnlyAfterSubmission_andReceiptsAreThenLocked() throws Exception {
        String receiptId = uploadReceipt("receipt.pdf");

        mockMvc.perform(get("/api/receipts/{id}/url", receiptId).with(user("manager", "MANAGER")))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/claims/{id}/submit", claimId).with(employee(owner))).andExpect(status().isOk());

        mockMvc.perform(get("/api/receipts/{id}/url", receiptId).with(user("manager", "MANAGER")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/receipts/{id}/url", receiptId).with(user("finance", "FINANCE")))
                .andExpect(status().isOk());

        upload(owner, "late.pdf", PDF).andExpect(status().isConflict());
        mockMvc.perform(delete("/api/receipts/{id}", receiptId).with(employee(owner))).andExpect(status().isConflict());
        assertEquals(1, storedFiles());
    }

    @Test
    void deleteReceipt_removesRecordAndFile() throws Exception {
        String receiptId = uploadReceipt("receipt.pdf");

        mockMvc.perform(delete("/api/receipts/{id}", receiptId).with(employee(owner))).andExpect(status().isNoContent());

        getClaim().andExpect(jsonPath("$.items[0].receipts.length()").value(0));
        assertEquals(0, storedFiles());
    }

    @Test
    void updateClaim_keepsReceiptsOfEditedItems_andRemovesFilesOfDroppedItems() throws Exception {
        String receiptId = uploadReceipt("receipt.pdf");

        // Edit the item and add another: the receipt stays
        mockMvc.perform(updateClaim(claimBody(itemBody(itemId, "Taxi to client"), itemBody(null, "Lunch"), itemBody(null, "Parking"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(30.0))
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].id").value(itemId))
                .andExpect(jsonPath("$.items[0].description").value("Taxi to client"))
                .andExpect(jsonPath("$.items[0].receipts[0].id").value(receiptId))
                // The frontend relies on new items keeping the order they were sent in
                .andExpect(jsonPath("$.items[1].id").isNotEmpty())
                .andExpect(jsonPath("$.items[1].description").value("Lunch"))
                .andExpect(jsonPath("$.items[2].description").value("Parking"));
        assertEquals(1, storedFiles());

        // Drop the original item: its receipt and file go too
        mockMvc.perform(updateClaim(claimBody(itemBody(null, "Dinner")))).andExpect(status().isOk());
        getClaim()
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].description").value("Dinner"));
        assertEquals(0, storedFiles());
    }

    @Test
    void updateClaim_whenItemIsUnknown_isRejectedWithoutChanges() throws Exception {
        uploadReceipt("receipt.pdf");

        mockMvc.perform(updateClaim(claimBody(itemBody(UUID.randomUUID().toString(), "Not mine"))))
                .andExpect(status().isBadRequest());

        getClaim()
                .andExpect(jsonPath("$.items[0].id").value(itemId))
                .andExpect(jsonPath("$.items[0].receipts.length()").value(1));
        assertEquals(1, storedFiles());
    }

    @Test
    void deleteClaim_removesReceiptFiles() throws Exception {
        uploadReceipt("receipt.pdf");

        mockMvc.perform(delete("/api/claims/{id}", claimId).with(employee(owner))).andExpect(status().isNoContent());

        assertEquals(0, storedFiles());
    }

    private String uploadReceipt(String filename) throws Exception {
        String body = upload(owner, filename, PDF)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions upload(String subject, String filename, byte[] content) throws Exception {
        return mockMvc.perform(multipart("/api/claims/{claimId}/items/{itemId}/receipts", claimId, itemId)
                .file(new MockMultipartFile("file", filename, "application/pdf", content))
                .with(employee(subject)));
    }

    private ResultActions getClaim() throws Exception {
        return mockMvc.perform(get("/api/claims/claim-by-employee/{id}", claimId).with(employee(owner)))
                .andExpect(status().isOk());
    }

    private RequestBuilder updateClaim(String body) {
        return put("/api/claims/{id}", claimId).with(employee(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private long storedFiles() {
        List<S3Object> files = s3Client.listObjectsV2(request -> request
                .bucket(BUCKET)
                .prefix("receipts/" + claimId + "/")).contents();
        return files.size();
    }

    private static String claimBody(String... items) {
        return """
                {"title": "Client visit", "description": "Travel", "items": [%s]}
                """.formatted(String.join(",", items));
    }

    private static String itemBody(String id, String description) {
        return """
                {"id": %s, "description": "%s", "amount": 10.00, "expenseDate": "2026-12-01", "category": "OTHER"}
                """.formatted(id == null ? "null" : "\"" + id + "\"", description);
    }

    private static RequestPostProcessor employee(String subject) {
        return user(subject, "EMPLOYEE");
    }

    private static RequestPostProcessor user(String subject, String role) {
        return jwt().jwt(token -> token.subject(subject)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private String createEmployee() {
        String subject = "keycloak-" + UUID.randomUUID();

        AppUser employee = new AppUser();
        employee.setIdentityProviderId(subject);
        employee.setUsername(subject);
        employee.setEmail(subject + "@example.com");
        employee.setFirstName("Test");
        employee.setLastName("Employee");
        employee.setRole(EnumUserRole.EMPLOYEE);
        appUserRepository.save(employee);

        return subject;
    }
}
