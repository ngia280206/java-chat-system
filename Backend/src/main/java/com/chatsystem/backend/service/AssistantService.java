package com.chatsystem.backend.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public class AssistantService {
    private final SessionService sessions;
    private final HttpClient http;
    private final String url;
    private final String apiKey;
    private final String model;
    private final ObjectMapper json = new ObjectMapper();

    public AssistantService(SessionService sessions) {
        this(sessions, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                System.getenv("LLM_API_URL"), System.getenv("LLM_API_KEY"), System.getenv("LLM_MODEL"));
    }

    public AssistantService(SessionService sessions, HttpClient http, String url, String apiKey, String model) {
        this.sessions = sessions;
        this.http = http;
        this.url = url;
        this.apiKey = apiKey;
        this.model = model;
    }

    public String suggest(String token, String mode, String text) throws SQLException, IOException {
        requireUser(token);
        if (text == null || text.isBlank() || text.length() > 8000) {
            throw new IllegalArgumentException("Draft text must have 1–8000 characters.");
        }
        if (mode == null) throw new IllegalArgumentException("Choose REWRITE or SUGGEST.");
        String instruction = switch (mode) {
            case "REWRITE" -> "Rewrite the user's chat draft clearly and naturally in the same language. Preserve its meaning. Return only the rewritten draft.";
            case "SUGGEST" -> "Suggest a concise chat message based only on the user's draft or request, in the same language. Return only the suggested draft.";
            default -> throw new IllegalArgumentException("Choose REWRITE or SUGGEST.");
        };
        instruction += " Write a single-line plain text chat message. Avoid Markdown headings, lists, emphasis and code fences unless the user explicitly requests them."
                + " Put explicitly requested literal markup inside backticks so its punctuation can be preserved.";
        if (url == null || url.isBlank() || apiKey == null || apiKey.isBlank() || model == null || model.isBlank()) {
            throw new IOException("Dịch vụ trợ lý chưa được cấu hình.");
        }
        HttpRequest request;
        try {
            String body = json.writeValueAsString(Map.of("model", model, "stream", false, "max_tokens", 512,
                    "messages", List.of(Map.of("role", "system", "content", instruction),
                            Map.of("role", "user", "content", text))));
            request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        } catch (IllegalArgumentException invalidConfiguration) {
            throw new IOException("Cấu hình dịch vụ trợ lý không hợp lệ.");
        }
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException timeout) {
            throw timeout;
        } catch (IOException unavailable) {
            throw new IOException("Không thể kết nối dịch vụ trợ lý. Hãy thử lại sau.");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Yêu cầu trợ lý đã bị ngắt.");
        }
        requireUser(token);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Dịch vụ trợ lý từ chối yêu cầu. Hãy thử lại sau.");
        }
        try {
            var root = json.readTree(response.body());
            if (root == null) throw new IOException("Dịch vụ trợ lý trả kết quả trống.");
            var content = root.path("choices").path(0).path("message").path("content");
            if (!content.isTextual() || content.asText().isBlank()) throw new IOException("Dịch vụ trợ lý trả kết quả trống.");
            String draft = chatDraft(content.asText());
            if (draft.isEmpty()) throw new IOException("Dịch vụ trợ lý trả kết quả trống.");
            return draft;
        } catch (JsonProcessingException invalidResponse) {
            throw new IOException("Phản hồi của dịch vụ trợ lý không hợp lệ.");
        }
    }

    private static final java.util.regex.Pattern INLINE_FORMAT = java.util.regex.Pattern.compile(
            "`([^`]+)`|(?<![\\w\\\\])([*]{1,2}|_{1,2})(?=\\S)(.+?)(?<=\\S)\\2(?!\\w)");

    static String chatDraft(String reply) {
        var parts = new java.util.ArrayList<String>();
        boolean fenced = false;
        for (String line : reply.split("\\R")) {
            line = line.strip();
            if (line.matches("^```[\\w+-]*$")) {
                fenced = !fenced;
                continue;
            }
            if (!fenced) {
                line = line.replaceFirst("^(?:#{1,6}|[-+*])\\h+", "");
                line = INLINE_FORMAT.matcher(line).replaceAll(match ->
                        java.util.regex.Matcher.quoteReplacement(match.group(1) != null ? match.group(1) : match.group(3)));
            }
            if (!line.isBlank()) parts.add(line);
        }
        return String.join(" ", parts);
    }

    private void requireUser(String token) throws SQLException {
        if (sessions.requireUser(token) == null) throw new SecurityException("Invalid or expired session token.");
    }
}
