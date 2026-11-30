package com.chatsystem.shared.remote;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.ProfileVisibility;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.protocol.ApiRequest;
import com.chatsystem.shared.service.ProfileService;
import com.chatsystem.shared.validation.*;
import java.io.IOException;
import java.time.LocalDate;
import java.time.DateTimeException;
import java.util.*;
import java.util.function.Supplier;

public final class RemoteProfileService implements ProfileService {
    private final ApiClient client;
    private final Supplier<String> token;
    private final Supplier<UserAccount> current;

    public RemoteProfileService(ApiClient client, Supplier<String> token, Supplier<UserAccount> current) {
        this.client = client;
        this.token = token;
        this.current = current;
    }

    @Override
    public ValidationResult<UserAccount> updateProfile(String name, String username, String bio, ProfileVisibility visibility) {
        UserAccount user = current.get();
        if (user == null) return failure("Cần đăng nhập trước.");
        return updateProfile(name, username, bio, visibility, user.getAddress(), user.getDateOfBirth(), user.getGender());
    }

    @Override
    public ValidationResult<UserAccount> updateProfile(String name, String username, String bio, ProfileVisibility visibility,
            String address, LocalDate birth, String gender) {
        if (name == null || name.isBlank()) return failure("Cần nhập tên hiển thị.");
        String sessionToken = token.get();
        if (sessionToken == null) return failure("Cần đăng nhập trước.");
        var payload = Map.<String, Object>of("displayName", name, "address", Objects.toString(address, ""),
                "dateOfBirth", Objects.toString(birth, ""), "gender", "Not specified".equals(gender) ? "" : Objects.toString(gender, ""));
        try {
            var response = client.send(new ApiRequest(UUID.randomUUID().toString(), "UPDATE_PROFILE", sessionToken, payload));
            if (!response.isSuccess()) return failure(response.getMessage());
            return ValidationResult.success(RemoteAuthService.mapUser(response.getData()));
        } catch (IOException e) {
            return failure("Không thể liên lạc với backend.");
        } catch (IllegalArgumentException | ClassCastException | DateTimeException e) {
            return failure("Backend trả dữ liệu hồ sơ không hợp lệ.");
        }
    }

    private static ValidationResult<UserAccount> failure(String message) {
        return ValidationResult.failure(List.of(ValidationError.global(
                message == null || message.isBlank() ? "Không thể lưu hồ sơ." : message)));
    }
}
