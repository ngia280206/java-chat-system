package com.chatsystem.backend.handler;

import com.chatsystem.backend.model.LoginResult;
import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.model.UserInfo;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.AuthService;
import com.chatsystem.backend.service.ProfileService;

public class AuthHandler {
    private final AuthService authService;
    private final ProfileService profileService;

    public AuthHandler(AuthService authService, ProfileService profileService) {
        this.authService = authService;
        this.profileService = profileService;
    }
    public ApiResponse handle(ApiRequest request){
        String requestId = request.getRequestId();
        String type = request.getType();
        if (type == null || type.isBlank()) {
            return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Thiếu loại yêu cầu.");
        }
        var payload = request.getPayload();
        switch (type) {
            case "ADMIN_LOGIN":
            case "LOGIN":
                if (payload == null
                        || !(payload.get("email") instanceof String email)
                        || email.isBlank()
                        || !(payload.get("password") instanceof String password)
                        || password.isEmpty()) {
                    return new ApiResponse(requestId, false, null, "VALIDATION_ERROR",
                            "Cần nhập email và mật khẩu.");
                }
                try {
                    LoginResult loginResult = authService.login(email, password, type.equals("ADMIN_LOGIN"));
                    return new ApiResponse(requestId, true, loginResult.toMap(), null, null);
                } catch (AuthService.AccountLockedException locked) {
                    return new ApiResponse(requestId, false, null, "ACCOUNT_LOCKED", locked.getMessage());
                } catch (Exception e) {
                    return new ApiResponse(requestId, false, null, "LOGIN_FAILED", e.getMessage());
                }
            case "LOGOUT":
                String token = request.getToken();
                try {
                    authService.logout(token);
                    return new ApiResponse(requestId, true, null, null, null);
                } catch (Exception e) {
                    return new ApiResponse(requestId, false, null, "LOGOUT_FAILED", e.getMessage());
                }
            case "REGISTER":
                if (payload == null
                        || !(payload.get("displayName") instanceof String displayName)
                        || displayName.isBlank()
                        || !(payload.get("email") instanceof String regEmail)
                        || regEmail.isBlank()
                        || !(payload.get("password") instanceof String regPassword)
                        || regPassword.isEmpty()
                        || !(payload.get("confirmPassword") instanceof String confirmPassword)
                        || confirmPassword.isEmpty()
                        || !(payload.get("termsAccepted") instanceof Boolean termsAccepted)
                        || !termsAccepted) {
                    return new ApiResponse(requestId, false, null, "VALIDATION_ERROR",
                            "Cần nhập đầy đủ thông tin đăng ký và đồng ý với điều khoản.");
                }
                try {
                    UserAccount user = authService.register(displayName, regEmail, regPassword, confirmPassword, termsAccepted);
                    return new ApiResponse(requestId, true, UserInfo.from(user).toMap(), null, null);
                } catch (java.sql.SQLException e) {
                    if ("23505".equals(e.getSQLState())) return new ApiResponse(requestId, false, null, "ACCOUNT_EXISTS", "Email or username already exists.");
                    return new ApiResponse(requestId, false, null, "REGISTER_FAILED", "Could not create the account.");
                } catch (Exception e) {
                    return new ApiResponse(requestId, false, null, "REGISTER_FAILED", e.getMessage());
                }
                
            case "UPDATE_PROFILE":
                if (payload == null
                        || !(payload.get("displayName") instanceof String newDisplayName)
                        || newDisplayName.isBlank()
                        || !(payload.get("dateOfBirth") instanceof String dateOfBirthStr)
                        || !(payload.get("gender") instanceof String gender)
                        || !(payload.get("address") instanceof String address)) {
                    return new ApiResponse(requestId, false, null, "VALIDATION_ERROR",
                            "Cần nhập đầy đủ thông tin hồ sơ.");
                }
                java.time.LocalDate dateOfBirth = null;
                if (dateOfBirthStr != null && !dateOfBirthStr.isEmpty()) {
                    try {
                        dateOfBirth = java.time.LocalDate.parse(dateOfBirthStr);
                    } catch (java.time.format.DateTimeParseException e) {
                        return new ApiResponse(requestId, false, null, "INVALID_DATE_FORMAT", "Invalid date format for dateOfBirth. Expected format: YYYY-MM-DD");
                    }
                }
                String updateToken = request.getToken();
                if (updateToken == null || updateToken.isBlank()) {
                    return new ApiResponse(requestId, false, null, "VALIDATION_ERROR",
                            "Cần nhập token để cập nhật hồ sơ.");
                }
                try {
                    UserAccount user =profileService.updateProfile(updateToken, newDisplayName, dateOfBirth, gender, address);
                    return new ApiResponse(requestId, true, UserInfo.from(user).toMap(), null, null);
                } catch (Exception e) {
                    return new ApiResponse(requestId, false, null, "UPDATE_PROFILE_FAILED", e.getMessage());
                }
            case "CHANGE_PASSWORD":
                if (payload == null
                        || !(payload.get("currentPassword") instanceof String currentPassword)
                        || currentPassword.isEmpty()
                        || !(payload.get("newPassword") instanceof String newPassword)
                        || newPassword.isEmpty()) {
                    return new ApiResponse(requestId, false, null, "VALIDATION_ERROR",
                            "Cần nhập mật khẩu hiện tại và mật khẩu mới.");
                }
                String changeToken = request.getToken();
                if (changeToken == null || changeToken.isBlank()) {
                    return new ApiResponse(requestId, false, null, "VALIDATION_ERROR",
                            "Cần nhập token để thay đổi mật khẩu.");
                }
                try {
                    authService.changePassword(changeToken, currentPassword, newPassword);
                    return new ApiResponse(requestId, true, null, null, null);
                } catch (Exception e) {
                    return new ApiResponse(requestId, false, null, "CHANGE_PASSWORD_FAILED", e.getMessage());
                }
            case "REQUEST_PASSWORD_RESET":
                if (payload == null
                        || !(payload.get("email") instanceof String resetEmail)
                        || resetEmail.isBlank()) {
                    return new ApiResponse(requestId, false, null, "VALIDATION_ERROR",
                            "Cần nhập email để đặt lại mật khẩu.");
                }
                try {
                    authService.requestPasswordReset(resetEmail);
                    return new ApiResponse(requestId, true, null, null, null);
                } catch (Exception e) {
                    return new ApiResponse(requestId, false, null, "REQUEST_PASSWORD_RESET_FAILED", e.getMessage());
                }
            case "APP_OPEN":
                String appOpenToken = request.getToken();
                if (appOpenToken == null || appOpenToken.isBlank()) {
                    return new ApiResponse(requestId, false, null, "VALIDATION_ERROR",
                            "Cần nhập token để ghi nhận mở ứng dụng.");
                }

                try {
                    authService.recordAppOpen(appOpenToken);
                    return new ApiResponse(requestId, true, null, null, null);
                } catch (SecurityException e) {
                        return new ApiResponse(requestId, false, null, "UNAUTHORIZED", e.getMessage());
                    } catch (Exception e) {
                            return new ApiResponse(requestId, false, null, "INTERNAL_ERROR",
                            "Không thể ghi nhận lượt mở ứng dụng.");
                        }
            default:
                return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
        }
    }
}
