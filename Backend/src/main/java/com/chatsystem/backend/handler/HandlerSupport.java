package com.chatsystem.backend.handler;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.chatsystem.backend.protocol.ApiResponse;

final class HandlerSupport {
    private HandlerSupport() {
    }

    static long integer(Object value, String field) {
        if (value instanceof Number number) {
            try {
                return new BigDecimal(number.toString()).longValueExact();
            } catch (ArithmeticException | NumberFormatException e) {
                throw new IllegalArgumentException(field + " must be a whole number within the long range.");
            }
        }
        throw new IllegalArgumentException(field + " must be a whole number.");
    }

    static long id(Map<String, Object> payload, String field) {
        long value = integer(payload.get(field), field);
        if (value <= 0) {
            throw new IllegalArgumentException(field + " must be positive.");
        }
        return value;
    }

    static Long cursor(Map<String, Object> payload, String field) {
        if (!payload.containsKey(field) || payload.get(field) == null) {
            return null;
        }
        return integer(payload.get(field), field);
    }

    static int limit(Map<String, Object> payload) {
        if (!payload.containsKey("limit")) {
            return 50;
        }
        long value = integer(payload.get("limit"), "limit");
        if (value < 1 || value > 200) {
            throw new IllegalArgumentException("Page size must be between 1 and 200.");
        }
        return (int) value;
    }

    static String text(Map<?, ?> payload, String field) {
        if (!(payload.get(field) instanceof String value) || value.isBlank()) {
            throw new IllegalArgumentException(field + " cannot be empty.");
        }
        return value;
    }

    static String optionalText(Map<String, Object> payload, String field) {
        Object value = payload.get(field);
        if (value == null) return null;
        if (!(value instanceof String text)) throw new IllegalArgumentException(field + " must be text.");
        return text;
    }

    static int version(Map<String, Object> payload, String field, boolean allowZero) {
        long value = integer(payload.get(field), field);
        if (value < (allowZero ? 0 : 1) || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(field + " is outside the supported key version range.");
        }
        return (int) value;
    }

    static byte[] bytes(Map<?, ?> payload, String field) {
        String value = text(payload, field);
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(field + " must contain valid Base64.");
        }
    }

    static List<Long> ids(Map<String, Object> payload, String field) {
        if (!(payload.get(field) instanceof List<?> values)) {
            throw new IllegalArgumentException(field + " must be a list of IDs.");
        }
        List<Long> result = new ArrayList<>();
        for (Object value : values) {
            long id = integer(value, field);
            if (id <= 0) throw new IllegalArgumentException(field + " must contain positive IDs.");
            result.add(id);
        }
        return result;
    }

    static ApiResponse failure(String requestId, Exception failure) {
        return failure(requestId, null, failure);
    }

    static ApiResponse failure(String requestId, String requestType, Exception failure) {
        if (failure instanceof SecurityException) {
            return new ApiResponse(requestId, false, null, "UNAUTHORIZED", failure.getMessage());
        }
        if (failure instanceof IllegalArgumentException) {
            return new ApiResponse(requestId, false, null, "VALIDATION_ERROR", failure.getMessage());
        }
        if (failure instanceof SQLException sql) {
            String state = sql.getSQLState();
            String message = sql.getMessage() == null ? "" : sql.getMessage().toLowerCase(Locale.ROOT);
            if ("42501".equals(state)) {
                return new ApiResponse(requestId, false, null, "FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.");
            }
            // A rotation can commit between the service version check and the INSERT trigger.
            boolean staleEncryptedSend = "MESSAGE_SEND_ENCRYPTED".equals(requestType) && "23514".equals(state)
                    && message.contains("e2ee requires ciphertext and the current group key version");
            if (staleEncryptedSend || ("23505".equals(state) && message.contains("key version"))) {
                return new ApiResponse(requestId, false, null, "CONFLICT", "Phiên bản khóa nhóm đã thay đổi. Hãy tải lại nhóm.");
            }
            if ("23505".equals(state)) {
                return new ApiResponse(requestId, false, null, "CONFLICT", "Quan hệ hoặc yêu cầu này đã tồn tại.");
            }
            if ("23514".equals(state)) {
                if (message.contains("blocked")) {
                    return new ApiResponse(requestId, false, null, "BLOCKED", "Thao tác bị từ chối do chặn người dùng.");
                }
                if (message.contains("membership is required") || message.contains("current member")
                        || message.contains("not visible to this account")) {
                    return new ApiResponse(requestId, false, null, "FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.");
                }
                if (message.contains("already friends") || message.contains("pending request can transition")) {
                    return new ApiResponse(requestId, false, null, "CONFLICT", "Trạng thái quan hệ hoặc lời mời đã thay đổi.");
                }
            }
            if ("23514".equals(state) || "23503".equals(state) || "22001".equals(state)) {
                return new ApiResponse(requestId, false, null, "VALIDATION_ERROR", "Dữ liệu hoặc trạng thái tài khoản không hợp lệ.");
            }
        }
        return new ApiResponse(requestId, false, null, "INTERNAL_ERROR", "Không thể xử lý yêu cầu. Vui lòng thử lại.");
    }
}
