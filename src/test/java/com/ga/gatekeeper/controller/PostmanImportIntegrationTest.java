package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.JwtUtils;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "app.encryption.secret=abcdefghijklmnopqrstuvwxyz123456")
class PostmanImportIntegrationTest {

    private static final String SAMPLE_COLLECTION_RESOURCE = "postman/sample-collection-v2.1.json";
    private static final int EXPECTED_ROUTE_COUNT = 4;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private MembershipRepository membershipRepository;

    @Autowired
    private ApiServiceRepository apiServiceRepository;

    @Test
    @DisplayName("Should create API service and route rules from Postman collection")
    void shouldCreateServiceAndRoutesFromPostmanCollection() throws Exception {
        Cookie ownerCookie = loginUser("postman-create-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Postman Create Org", "postman-create-org");

        mockMvc.perform(multipart(HttpMethod.POST,
                        "/api/organizations/{organizationId}/services/import/postman",
                        organizationId)
                        .file(sampleCollectionFile())
                        .param("defaultRequiredScope", "users:read")
                        .cookie(ownerCookie))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.service.id").value(notNullValue()))
                .andExpect(jsonPath("$.service.name").value("Sample API"))
                .andExpect(jsonPath("$.service.slug").value("sample-api"))
                .andExpect(jsonPath("$.service.base_url").value("https://api.example.com"))
                .andExpect(jsonPath("$.routes_created").value(EXPECTED_ROUTE_COUNT))
                .andExpect(jsonPath("$.routes_updated").value(0))
                .andExpect(jsonPath("$.routes_skipped").value(0))
                .andExpect(jsonPath("$.issues", hasSize(0)));

        assertThat(apiServiceRepository.countByOrganizationId(organizationId)).isEqualTo(1);

        UUID serviceId = apiServiceRepository.findByOrganizationIdAndSlug(organizationId, "sample-api")
                .orElseThrow()
                .getId();

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules",
                        organizationId,
                        serviceId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(EXPECTED_ROUTE_COUNT)))
                .andExpect(jsonPath("$.data.items[?(@.method == 'GET' && @.path_pattern == '/users/{id}')].required_scope")
                        .value("users:read"))
                .andExpect(jsonPath("$.data.items[?(@.method == 'PUT' && @.path_pattern == '/users/{userId}')].required_scope")
                        .value("users:read"))
                .andExpect(jsonPath("$.data.items[?(@.method == 'GET' && @.path_pattern == '/health')].required_scope")
                        .value("users:read"))
                .andExpect(jsonPath("$.data.items[?(@.method == 'GET' && @.path_pattern == '/users')].required_scope")
                        .value("users:read"));
    }

    @Test
    @DisplayName("Should update duplicate route rules when re-importing the same collection")
    void shouldUpdateDuplicateRoutesOnReimport() throws Exception {
        Cookie ownerCookie = loginUser("postman-reimport-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Postman Reimport Org", "postman-reimport-org");

        MvcResult initialImport = mockMvc.perform(multipart(HttpMethod.POST,
                        "/api/organizations/{organizationId}/services/import/postman",
                        organizationId)
                        .file(sampleCollectionFile())
                        .param("defaultRequiredScope", "users:read")
                        .cookie(ownerCookie))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.routes_created").value(EXPECTED_ROUTE_COUNT))
                .andReturn();

        UUID serviceId = extractServiceIdFromImportResponse(initialImport.getResponse().getContentAsString());

        mockMvc.perform(multipart(HttpMethod.POST,
                        "/api/organizations/{organizationId}/services/import/postman",
                        organizationId)
                        .file(sampleCollectionFile())
                        .param("defaultRequiredScope", "users:write")
                        .param("serviceId", serviceId.toString())
                        .cookie(ownerCookie))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.service.id").value(serviceId.toString()))
                .andExpect(jsonPath("$.routes_created").value(0))
                .andExpect(jsonPath("$.routes_updated").value(EXPECTED_ROUTE_COUNT))
                .andExpect(jsonPath("$.routes_skipped").value(0))
                .andExpect(jsonPath("$.issues", hasSize(0)));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules",
                        organizationId,
                        serviceId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(EXPECTED_ROUTE_COUNT)))
                .andExpect(jsonPath("$.data.items[?(@.method == 'GET' && @.path_pattern == '/health')].required_scope")
                        .value("users:write"));
    }

    @Test
    @DisplayName("Should import route rules into an existing service when serviceId is provided")
    void shouldImportRoutesIntoExistingService() throws Exception {
        Cookie ownerCookie = loginUser("postman-existing-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Postman Existing Org", "postman-existing-org");
        UUID existingServiceId = createApiService(
                ownerCookie,
                organizationId,
                "Existing Service",
                "existing-service"
        );

        mockMvc.perform(multipart(HttpMethod.POST,
                        "/api/organizations/{organizationId}/services/import/postman",
                        organizationId)
                        .file(sampleCollectionFile())
                        .param("defaultRequiredScope", "api:access")
                        .param("serviceId", existingServiceId.toString())
                        .cookie(ownerCookie))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.service.id").value(existingServiceId.toString()))
                .andExpect(jsonPath("$.service.name").value("Existing Service"))
                .andExpect(jsonPath("$.service.slug").value("existing-service"))
                .andExpect(jsonPath("$.routes_created").value(EXPECTED_ROUTE_COUNT))
                .andExpect(jsonPath("$.routes_updated").value(0));

        assertThat(apiServiceRepository.countByOrganizationId(organizationId)).isEqualTo(1);

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules",
                        organizationId,
                        existingServiceId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(EXPECTED_ROUTE_COUNT)))
                .andExpect(jsonPath("$.data.items[0].required_scope").value("api:access"));
    }

    @Test
    @DisplayName("Should allow ORG_OWNER to import Postman collections and deny ORG_VIEWER")
    void shouldEnforcePostmanImportRbac() throws Exception {
        Cookie ownerCookie = loginUser("postman-rbac-owner@example.com");
        Cookie viewerCookie = loginUser("postman-rbac-viewer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Postman RBAC Org", "postman-rbac-org");
        addOrgMember("postman-rbac-viewer@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);

        mockMvc.perform(multipart(HttpMethod.POST,
                        "/api/organizations/{organizationId}/services/import/postman",
                        organizationId)
                        .file(sampleCollectionFile())
                        .param("defaultRequiredScope", "users:read")
                        .cookie(viewerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(multipart(HttpMethod.POST,
                        "/api/organizations/{organizationId}/services/import/postman",
                        organizationId)
                        .file(sampleCollectionFile())
                        .param("defaultRequiredScope", "users:read")
                        .cookie(ownerCookie))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.routes_created").value(EXPECTED_ROUTE_COUNT));
    }

    @Test
    @DisplayName("Should reject invalid Postman collection files with 400")
    void shouldRejectInvalidPostmanCollectionFile() throws Exception {
        Cookie ownerCookie = loginUser("postman-invalid-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Postman Invalid Org", "postman-invalid-org");

        mockMvc.perform(multipart(HttpMethod.POST,
                        "/api/organizations/{organizationId}/services/import/postman",
                        organizationId)
                        .file(new MockMultipartFile(
                                "file",
                                "collection.txt",
                                "text/plain",
                                "not a postman collection".getBytes(StandardCharsets.UTF_8)))
                        .param("defaultRequiredScope", "users:read")
                        .cookie(ownerCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.file").exists());

        mockMvc.perform(multipart(HttpMethod.POST,
                        "/api/organizations/{organizationId}/services/import/postman",
                        organizationId)
                        .file(new MockMultipartFile(
                                "file",
                                "collection.json",
                                "application/json",
                                "{ not-json".getBytes(StandardCharsets.UTF_8)))
                        .param("defaultRequiredScope", "users:read")
                        .cookie(ownerCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.file").exists());
    }

    private MockMultipartFile sampleCollectionFile() throws IOException {
        return new MockMultipartFile(
                "file",
                "sample-collection-v2.1.json",
                "application/json",
                readFixture(SAMPLE_COLLECTION_RESOURCE)
        );
    }

    private static byte[] readFixture(String resourcePath) throws IOException {
        try (InputStream inputStream = PostmanImportIntegrationTest.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (inputStream == null) {
                throw new IllegalStateException("Missing test resource: " + resourcePath);
            }
            return inputStream.readAllBytes();
        }
    }

    private Cookie loginUser(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Test User"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andReturn();

        return loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);
    }

    private UUID createOrganization(Cookie authCookie, String name, String slug) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "slug": "%s"
                                }
                                """.formatted(name, slug)))
                .andExpect(status().isCreated())
                .andReturn();

        return extractIdFromResponse(result.getResponse().getContentAsString());
    }

    private UUID createApiService(Cookie authCookie, UUID organizationId, String name, String slug) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations/{organizationId}/services", organizationId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "slug": "%s",
                                  "base_url": "https://api.example.com"
                                }
                                """.formatted(name, slug)))
                .andExpect(status().isCreated())
                .andReturn();

        return extractIdFromResponse(result.getResponse().getContentAsString());
    }

    private void addOrgMember(String email, UUID organizationId, String roleCode) {
        User user = userRepository.findByEmail(email).orElseThrow();
        Organization organization = organizationRepository.findById(organizationId).orElseThrow();
        Role role = roleRepository.findByCode(roleCode).orElseThrow();

        Membership membership = new Membership();
        membership.setUser(user);
        membership.setOrganization(organization);
        membership.setRole(role);
        membership.setStatus(MembershipStatus.ACTIVE);
        membershipRepository.save(membership);
    }

    private static UUID extractIdFromResponse(String responseBody) {
        String idField = "\"id\":\"";
        int start = responseBody.indexOf(idField) + idField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
    }

    private static UUID extractServiceIdFromImportResponse(String responseBody) {
        String serviceIdField = "\"service\":{\"id\":\"";
        int start = responseBody.indexOf(serviceIdField) + serviceIdField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
    }

}
