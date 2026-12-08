package com.chatsystem.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AssistantServiceTest extends AccountServiceFixture {
    private final ObjectMapper json = new ObjectMapper();

    @Test void bothModesRequestChatReadySingleLinePlainTextAndPreservePunctuation() throws Exception {
        AtomicReference<JsonNode> request = new AtomicReference<>();
        String reply = "Let's meet at 10:30; bring C++, #123, and *literal* characters!";
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat", exchange -> {
            request.set(json.readTree(exchange.getRequestBody()));
            byte[] body = json.writeValueAsBytes(Map.of("choices", List.of(Map.of("message", Map.of("content", reply)))));
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        try {
            SessionService sessions = new SessionService(users);
            String token = sessions.createSessionToken(1);
            AssistantService assistant = new AssistantService(sessions, HttpClient.newHttpClient(),
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/chat", "test-key", "test-model");
            for (String mode : List.of("REWRITE", "SUGGEST")) {
                String draft = "Make a message listing the time and items to bring.";
                assertEquals(reply, assistant.suggest(token, mode, draft));
                JsonNode messages = request.get().path("messages");
                assertEquals("system", messages.path(0).path("role").asText());
                String instruction = messages.path(0).path("content").asText();
                assertTrue(instruction.contains("plain text"), mode + " must request plain text");
                assertTrue(instruction.contains("single line"), mode + " must fit the composer");
                for (String formatting : List.of("Markdown", "headings", "bullets", "code fences", "emphasis")) {
                    assertTrue(instruction.contains(formatting), mode + " must address " + formatting);
                }
                assertTrue(instruction.contains("explicitly"));
                assertTrue(instruction.contains("punctuation"));
                assertEquals(draft, messages.path(1).path("content").asText());
            }
        } finally { server.stop(0); }
    }

    @Test void providerFailureDoesNotReturnAnApplicableDraft() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat", exchange -> {
            byte[] body = "provider detail".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(503, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        try {
            SessionService sessions = new SessionService(users);
            AssistantService assistant = new AssistantService(sessions, HttpClient.newHttpClient(),
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/chat", "test-key", "test-model");
            IOException error = assertThrows(IOException.class,
                    () -> assistant.suggest(sessions.createSessionToken(1), "REWRITE", "Original draft"));
            assertFalse(error.getMessage().contains("provider detail"));
        } finally { server.stop(0); }
    }
}
