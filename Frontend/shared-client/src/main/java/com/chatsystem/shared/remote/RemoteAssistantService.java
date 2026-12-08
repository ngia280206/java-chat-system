package com.chatsystem.shared.remote;

import java.io.IOException;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.service.AssistantService;
import com.chatsystem.shared.validation.ValidationResult;

public final class RemoteAssistantService extends RemoteService implements AssistantService {
    public RemoteAssistantService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish) {
        super(client, token, publish);
    }

    @Override public ValidationResult<String> suggest(String mode, String text) {
        try {
            Scope scope = sessionScope();
            Object result = request(scope, "ASSIST_DRAFT", Map.of("mode", mode, "text", text)).get("text");
            if (!(result instanceof String reply) || reply.isBlank()) throw new IOException("Empty assistant response");
            return ValidationResult.success(reply);
        } catch (IOException | RuntimeException error) { return failure(error); }
    }

    @Override public ValidationResult<String> reply(long conversationId, String prompt) { return suggest("SUGGEST", prompt); }
}
