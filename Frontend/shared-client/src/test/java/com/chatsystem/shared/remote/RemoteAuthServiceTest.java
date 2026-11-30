package com.chatsystem.shared.remote;

import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.protocol.ApiRequest;
import com.chatsystem.shared.protocol.ApiResponse;
import com.chatsystem.shared.validation.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RemoteAuthServiceTest {
    private StubApiClient client;
    private RemoteAuthService auth;

    @BeforeEach
    void setUp() {
        client = new StubApiClient();
        auth = new RemoteAuthService(client);
    }

    @Test
    void loginPublishesMappedUserTokenAndRememberedEmailToTheSameSession() {
        var session = auth.getSession();
        assertFalse(session.isAuthenticated());
        var result = auth.login("user@example.com", "Password1!", true);

        assertTrue(result.isSuccess());
        var user = result.value().orElseThrow();
        assertSame(session, auth.getSession());
        assertSame(user, session.getCurrentUser());
        assertTrue(session.isAuthenticated());
        assertEquals("token-1", auth.getToken());
        assertEquals("user@example.com", session.getRememberedEmail());
        assertEquals(7, user.getId());
        assertEquals("Test User", user.getDisplayName());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), user.getCreatedAt());
        assertNull(client.requests.get(0).getToken());
        assertEquals(Map.of("email", "user@example.com", "password", "Password1!"),
                client.requests.get(0).getPayload());
        assertEquals("APP_OPEN", client.lastRequest().getType());
        assertEquals("token-1", client.lastRequest().getToken());
    }

    @Test
    void registrationReturnsAccountWithoutReplacingAnExistingLogin() {
        auth.login("user@example.com", "Password1!", true);
        var signedIn = auth.getSession().getCurrentUser();
        client.data = userData();

        var result = auth.register("Test User", "user@example.com", "Password1!", "Password1!", true);

        assertTrue(result.isSuccess());
        assertSame(signedIn, auth.getSession().getCurrentUser());
        assertEquals("token-1", auth.getToken());
        assertNull(client.lastRequest().getToken());
        assertEquals("REGISTER", client.lastRequest().getType());
        assertEquals(Map.of("displayName", "Test User", "email", "user@example.com",
                "password", "Password1!", "confirmPassword", "Password1!", "termsAccepted", true),
                client.lastRequest().getPayload());

        var unauthenticated = new RemoteAuthService(client);
        assertTrue(unauthenticated.register("Test User", "user@example.com", "Password1!", "Password1!", true)
                .isSuccess());
        assertFalse(unauthenticated.getSession().isAuthenticated());
        assertNull(unauthenticated.getToken());
    }

    @Test
    void invalidInputAndUnsupportedResetStepsDoNotSendRequests() {
        assertFields(auth.login(null, " ", false), "email", "password");
        assertFields(auth.register(null, null, null, null, false),
                "displayName", "email", "password", "confirmPassword", "termsAccepted");
        assertFields(auth.changePassword(null, null, null), "currentPassword", "newPassword", "confirmPassword");
        assertFields(auth.changePassword("old", "new", "different"), "confirmPassword");
        assertFields(auth.beginPasswordReset(" "), "email");
        assertGlobalError(auth.changePassword("old", "new", "new"), "Cần đăng nhập trước.");
        String resetMessage = "Hãy dùng mật khẩu mới được gửi qua email để đăng nhập.";
        assertGlobalError(auth.verifyResetCode("123456"), resetMessage);
        assertGlobalError(auth.resetPassword("Password1!", "Password1!"), resetMessage);
        auth.logout();
        assertTrue(client.requests.isEmpty());
    }

    @Test
    void malformedLoginResponsesLeaveExistingSessionUntouched() {
        auth.login("user@example.com", "Password1!", true);
        var signedIn = auth.getSession().getCurrentUser();
        List<Map<String, Object>> invalidUsers = new ArrayList<>();
        for (String field : userData().keySet()) {
            Map<String, Object> incomplete = new HashMap<>(userData());
            incomplete.remove(field);
            invalidUsers.add(incomplete);
        }
        for (var entry : Map.of("id", "bad-id", "email", 42,
                "status", "UNKNOWN", "createdAt", "not-a-date").entrySet()) {
            Map<String, Object> invalid = new HashMap<>(userData());
            invalid.put(entry.getKey(), entry.getValue());
            invalidUsers.add(invalid);
        }
        for (Map<String, Object> invalid : invalidUsers) {
            client.data = Map.of("token", "replacement-token", "user", invalid);
            assertFalse(auth.login("other@example.com", "Password1!", false).isSuccess());
            assertSame(signedIn, auth.getSession().getCurrentUser());
            assertEquals("token-1", auth.getToken());
            assertEquals("user@example.com", auth.getSession().getRememberedEmail());
        }
        client.data = Map.of("token", "", "user", userData());
        assertFalse(auth.login("user@example.com", "Password1!", false).isSuccess());
        client.data = null;
        assertFalse(auth.login("user@example.com", "Password1!", false).isSuccess());
        assertSame(signedIn, auth.getSession().getCurrentUser());
    }

    @Test
    void malformedRegistrationReturnsValidationFailure() {
        client.data = null;
        assertFalse(auth.register("Test", "user@example.com", "Password1!", "Password1!", true).isSuccess());
        client.data = new HashMap<>(userData());
        client.data.put("createdAt", "invalid");
        assertFalse(auth.register("Test", "user@example.com", "Password1!", "Password1!", true).isSuccess());
        assertFalse(auth.getSession().isAuthenticated());
    }

    @Test
    void backendAndNetworkFailuresBecomeGlobalErrorsForEverySupportedWorkflow() {
        auth.login("user@example.com", "Password1!", true);
        client.success = false;
        client.message = "Backend rejected request";
        assertWorkflowErrors(client.message);
        client.message = null;
        assertGlobalError(auth.beginPasswordReset("user@example.com"), "Backend không thể xử lý yêu cầu.");

        client.failNetwork = true;
        assertWorkflowErrors("Không thể liên lạc với backend.");
        assertTrue(auth.getSession().isAuthenticated());
        assertEquals("token-1", auth.getToken());
    }

    @Test
    void passwordChangeAndEmailResetUseTheExpectedTokenAndUniqueRequestIds() {
        auth.login("user@example.com", "Password1!", false);
        assertTrue(auth.changePassword("Password1!", "Password2!", "Password2!").isSuccess());
        assertEquals("CHANGE_PASSWORD", client.lastRequest().getType());
        assertEquals("token-1", client.lastRequest().getToken());
        assertEquals(Map.of("currentPassword", "Password1!", "newPassword", "Password2!"),
                client.lastRequest().getPayload());

        assertTrue(auth.beginPasswordReset("user@example.com").isSuccess());
        assertEquals("REQUEST_PASSWORD_RESET", client.lastRequest().getType());
        assertNull(client.lastRequest().getToken());
        assertEquals(Map.of("email", "user@example.com"), client.lastRequest().getPayload());
        assertTrue(auth.getSession().isAuthenticated());
        assertEquals(client.requests.size(), client.requests.stream().map(ApiRequest::getRequestId).distinct().count());
        client.requests.forEach(request -> assertDoesNotThrow(() -> UUID.fromString(request.getRequestId())));
    }

    @Test
    void logoutAlwaysClearsLocalAuthenticationAndPreservesRememberedEmail() {
        for (String outcome : List.of("success", "backend-error", "network-error")) {
            auth.login("user@example.com", "Password1!", true);
            client.success = !outcome.equals("backend-error");
            client.failNetwork = outcome.equals("network-error");

            assertDoesNotThrow(auth::logout);
            assertEquals("LOGOUT", client.lastRequest().getType());
            assertEquals("token-1", client.lastRequest().getToken());
            assertTrue(client.lastRequest().getPayload().isEmpty());
            assertNull(auth.getToken());
            assertNull(auth.getSession().getCurrentUser());
            assertFalse(auth.getSession().isAuthenticated());
            assertEquals("user@example.com", auth.getSession().getRememberedEmail());
            client.success = true;
            client.failNetwork = false;
        }
        auth.login("user@example.com", "Password1!", false);
        auth.logout();
        assertEquals("", auth.getSession().getRememberedEmail());
    }

    private void assertWorkflowErrors(String message) {
        assertGlobalError(auth.login("user@example.com", "Password1!", false), message);
        assertGlobalError(auth.register("Test", "user@example.com", "Password1!", "Password1!", true), message);
        assertGlobalError(auth.changePassword("Password1!", "Password2!", "Password2!"), message);
        assertGlobalError(auth.beginPasswordReset("user@example.com"), message);
    }

    private static void assertFields(ValidationResult<?> result, String... fields) {
        assertFalse(result.isSuccess());
        assertEquals(List.of(fields), result.errors().stream().map(error -> error.field()).toList());
    }

    private static void assertGlobalError(ValidationResult<?> result, String message) {
        assertFalse(result.isSuccess());
        assertEquals(1, result.errors().size());
        assertTrue(result.errors().get(0).isGlobal());
        assertEquals(message, result.errors().get(0).message());
    }

    private static Map<String, Object> userData() {
        return Map.of("id", 7, "email", "user@example.com", "fullName", "Test User", "username", "testuser",
                "status", "ACTIVE", "createdAt", "2026-01-01T00:00:00Z");
    }

    private static final class StubApiClient extends ApiClient {
        private final List<ApiRequest> requests = new ArrayList<>();
        private Map<String, Object> data = Map.of("token", "token-1", "user", userData());
        private boolean success = true;
        private boolean failNetwork;
        private String message;

        private StubApiClient() { super("localhost", 0); }

        @Override
        public ApiResponse send(ApiRequest request) throws IOException {
            requests.add(request);
            if (failNetwork) throw new IOException("Simulated network failure");
            return new ApiResponse(request.getRequestId(), success, data, success ? null : "FAILED", message);
        }

        private ApiRequest lastRequest() { return requests.get(requests.size() - 1); }
    }
}
