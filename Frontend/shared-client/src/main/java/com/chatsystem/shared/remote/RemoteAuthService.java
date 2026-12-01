package com.chatsystem.shared.remote;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.UserStatus;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.protocol.ApiRequest;
import com.chatsystem.shared.protocol.ApiResponse;
import com.chatsystem.shared.service.AuthService;
import com.chatsystem.shared.session.UserSession;
import com.chatsystem.shared.validation.ValidationError;
import com.chatsystem.shared.validation.ValidationResult;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;

/**
 * Synchronous remote authentication. The UI integration must run network work on a
 * worker and marshal session property updates to the JavaFX application thread.
 */
public class RemoteAuthService implements AuthService {
    private static final System.Logger LOGGER = System.getLogger(RemoteAuthService.class.getName());
    private static final String NETWORK_ERROR = "Không thể liên lạc với backend.";
    private static final String EMAIL_RESET_MESSAGE =
            "Hãy dùng mật khẩu mới được gửi qua email để đăng nhập.";

    private final ApiClient apiClient;
    private final ReadOnlyObjectWrapper<UserAccount> current = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyStringWrapper remembered = new ReadOnlyStringWrapper("");
    private final UserSession session = new UserSession(
            current.getReadOnlyProperty(), remembered.getReadOnlyProperty());
    private volatile String token;
    private final java.util.function.Consumer<Runnable> publish;
    private boolean appOpenRecorded;
    private final boolean adminRequired;

    public RemoteAuthService(ApiClient apiClient) {
        this(apiClient, Runnable::run);
    }

    public RemoteAuthService(ApiClient apiClient, java.util.function.Consumer<Runnable> publish) {
        this(apiClient, publish, false);
    }

    public RemoteAuthService(ApiClient apiClient, java.util.function.Consumer<Runnable> publish, boolean adminRequired) {
        this.adminRequired = adminRequired;
        this.publish = Objects.requireNonNull(publish);
        this.apiClient = Objects.requireNonNull(apiClient);
    }

    public String getToken() {
        return token;
    }

    @Override
    public UserSession getSession() {
        return session;
    }

    @Override
    public ValidationResult<UserAccount> login(String email, String password, boolean rememberEmail) {
        List<ValidationError> errors = new ArrayList<>();
        requireValue(email, "email", "Cần nhập email.", errors);
        requireValue(password, "password", "Cần nhập mật khẩu.", errors);
        if (!errors.isEmpty()) return ValidationResult.failure(errors);

        try {
            ApiRequest request = new ApiRequest(UUID.randomUUID().toString(), adminRequired ? "ADMIN_LOGIN" : "LOGIN", null,
                    Map.of("email", email, "password", password));
            ApiResponse response = apiClient.send(request);
            if (!response.isSuccess()) return globalFailure(response.getMessage());

            Map<String, Object> data = response.getData();
            if (data == null
                    || !(data.get("token") instanceof String receivedToken)
                    || receivedToken.isBlank()
                    || !(data.get("user") instanceof Map<?, ?> userData)) {
                return globalFailure("Backend trả dữ liệu đăng nhập thiếu.");
            }

            UserAccount user = mapUser(userData);
            if (!appOpenRecorded) {
                try {
                    ApiResponse opened = apiClient.send(new ApiRequest(UUID.randomUUID().toString(),
                        "APP_OPEN", receivedToken, Map.of()));
                    if (!opened.isSuccess()) {
                        revokeUnpublished(receivedToken);
                        return globalFailure(opened.getMessage());
                    }
                    appOpenRecorded = true;
                } catch (IOException e) {
                    revokeUnpublished(receivedToken);
                    throw e;
                }
            }
            publish.accept(() -> {
                token = receivedToken;
                remembered.set(rememberEmail ? user.getEmail() : "");
                current.set(user);
            });
            return ValidationResult.success(user);
        } catch (IOException e) {
            return globalFailure(NETWORK_ERROR);
        } catch (IllegalArgumentException | ClassCastException | DateTimeException e) {
            return globalFailure("Backend trả dữ liệu tài khoản không hợp lệ.");
        }
    }

    @Override
    public ValidationResult<UserAccount> register(String displayName, String email, String password, String confirmPassword, boolean termsAccepted) {
        List<ValidationError> errors = new ArrayList<>();
        requireValue(displayName, "displayName", "Cần nhập tên hiển thị.", errors);
        requireValue(email, "email", "Cần nhập email.", errors);
        requireValue(password, "password", "Cần nhập mật khẩu.", errors);
        validateConfirmation(password, confirmPassword, errors);
        if (!termsAccepted) {
            errors.add(ValidationError.field("termsAccepted", "Cần đồng ý với điều khoản để đăng ký."));
        }
        if (!errors.isEmpty()) return ValidationResult.failure(errors);

        try {
            ApiRequest request = new ApiRequest(UUID.randomUUID().toString(), "REGISTER", null,
                    Map.of("displayName", displayName,
                            "email", email,
                            "password", password,
                            "confirmPassword", confirmPassword,
                            "termsAccepted", termsAccepted));
            ApiResponse response = apiClient.send(request);
            if (!response.isSuccess()) return globalFailure(response.getMessage());

            UserAccount user = mapUser(response.getData());
            return ValidationResult.success(user);
        } catch (IOException e) {
            return globalFailure(NETWORK_ERROR);
        } catch (IllegalArgumentException | ClassCastException | DateTimeException e) {
            return globalFailure("Backend trả dữ liệu tài khoản không hợp lệ.");
        }
    }

    @Override
    public ValidationResult<Void> changePassword(String currentPassword, String newPassword, String confirmPassword) {
        List<ValidationError> errors = new ArrayList<>();
        requireValue(currentPassword, "currentPassword", "Cần nhập mật khẩu hiện tại.", errors);
        requireValue(newPassword, "newPassword", "Cần nhập mật khẩu mới.", errors);
        validateConfirmation(newPassword, confirmPassword, errors);
        if (!errors.isEmpty()) return ValidationResult.failure(errors);
        if (token == null || token.isBlank()) return globalFailure("Cần đăng nhập trước.");

        try {
            ApiRequest request = new ApiRequest(UUID.randomUUID().toString(), "CHANGE_PASSWORD", token,
                    Map.of("currentPassword", currentPassword, "newPassword", newPassword));
            ApiResponse response = apiClient.send(request);
            if (!response.isSuccess()) return globalFailure(response.getMessage());
            return ValidationResult.success(null);
        } catch (IOException e) {
            return globalFailure(NETWORK_ERROR);
        }
    }

    @Override
    public ValidationResult<Void> beginPasswordReset(String email) {
        List<ValidationError> errors = new ArrayList<>();
        requireValue(email, "email", "Cần nhập email.", errors);
        if (!errors.isEmpty()) return ValidationResult.failure(errors);

        try {
            ApiRequest request = new ApiRequest(UUID.randomUUID().toString(), "REQUEST_PASSWORD_RESET", null,
                    Map.of("email", email));
            ApiResponse response = apiClient.send(request);
            if (!response.isSuccess()) return globalFailure(response.getMessage());
            return ValidationResult.success(null);
        } catch (IOException e) {
            return globalFailure(NETWORK_ERROR);
        }
    }

    @Override
    public ValidationResult<Void> verifyResetCode(String code) {
        return globalFailure(EMAIL_RESET_MESSAGE);
    }

    @Override
    public ValidationResult<Void> resetPassword(String newPassword, String confirmPassword) {
        return globalFailure(EMAIL_RESET_MESSAGE);
    }

    @Override
    public void logout() {
        try {
            if (token == null || token.isBlank()) return;
            ApiRequest request = new ApiRequest(UUID.randomUUID().toString(), "LOGOUT", token, Map.of());
            ApiResponse response = apiClient.send(request);
            if (!response.isSuccess()) {
                LOGGER.log(System.Logger.Level.WARNING, "Backend từ chối yêu cầu đăng xuất.");
            }
        } catch (IOException e) {
            LOGGER.log(System.Logger.Level.WARNING, NETWORK_ERROR);
        } finally {
            publish.accept(() -> {
                token = null;
                current.set(null);
            });
        }
    }

    private void revokeUnpublished(String receivedToken) {
        try {
            apiClient.send(new ApiRequest(UUID.randomUUID().toString(), "LOGOUT", receivedToken, Map.of()));
        } catch (IOException e) {
            LOGGER.log(System.Logger.Level.WARNING, NETWORK_ERROR);
        }
    }

    static UserAccount mapUser(Map<?, ?> userData) {
        if (userData == null || !(userData.get("id") instanceof Number id)) {
            throw new IllegalArgumentException("Backend trả thiếu mã tài khoản.");
        }
        String email = requiredText(userData, "email");
        String displayName = requiredText(userData, "fullName");
        String username = requiredText(userData, "username");
        UserStatus status = UserStatus.valueOf(requiredText(userData, "status"));
        Instant createdAt = Instant.parse(requiredText(userData, "createdAt"));
        String role = userData.containsKey("role") ? requiredText(userData, "role") : "USER";
        UserAccount user = new UserAccount(id.longValue(), email, displayName, username, "", status, createdAt, role);
        String birth = (String) userData.get("dateOfBirth");
        String gender = (String) userData.get("gender");
        user.updatePersonalDetails((String) userData.get("address"),
                birth == null ? null : java.time.LocalDate.parse(birth),
                gender == null || gender.isBlank() ? "Not specified" : gender);
        user.setOnline(Boolean.TRUE.equals(userData.get("online")));
        return user;
    }

    public void expireSession(String expectedToken) {
        publish.accept(() -> {
            if (Objects.equals(token, expectedToken)) {
                token = null;
                current.set(null);
            }
        });
    }

    private static String requiredText(Map<?, ?> data, String field) {
        if (!(data.get(field) instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("Backend trả dữ liệu không hợp lệ: " + field);
        }
        return text;
    }

    private static void requireValue(String value, String field, String message, List<ValidationError> errors) {
        if (value == null || value.isBlank()) errors.add(ValidationError.field(field, message));
    }

    private static void validateConfirmation(String password, String confirmPassword, List<ValidationError> errors) {
        if (confirmPassword == null || confirmPassword.isBlank() || !confirmPassword.equals(password)) {
            errors.add(ValidationError.field("confirmPassword", "Mật khẩu xác nhận chưa khớp."));
        }
    }

    private static <T> ValidationResult<T> globalFailure(String message) {
        String feedback = message == null || message.isBlank() ? "Backend không thể xử lý yêu cầu." : message;
        return ValidationResult.failure(List.of(ValidationError.global(feedback)));
    }
}
