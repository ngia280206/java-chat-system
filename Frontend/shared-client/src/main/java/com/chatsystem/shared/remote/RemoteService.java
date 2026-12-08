package com.chatsystem.shared.remote;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.protocol.ApiRequest;
import com.chatsystem.shared.protocol.ApiResponse;
import com.chatsystem.shared.validation.ValidationError;
import com.chatsystem.shared.validation.ValidationResult;

/** Shared transport and session checks for observable remote services. */
public abstract class RemoteService implements AutoCloseable {
    protected final ApiClient client;
    protected final Supplier<String> token;
    protected final Consumer<Runnable> publish;
    private long generation;
    private String activeToken;
    private final ThreadLocal<Scope> pinnedScope = new ThreadLocal<>();
    private volatile boolean closed;
    private Consumer<String> unauthorized = ignored -> { };

    public void onUnauthorized(Consumer<String> handler) { unauthorized = Objects.requireNonNull(handler); }

    protected record Scope(String token, long generation) { }

    public String sessionToken() { return token.get(); }
    public boolean isClosed() { return closed; }

    @Override public synchronized void close() { closed = true; generation++; activeToken = null; }

    @FunctionalInterface public interface SessionWork<T> { T run() throws IOException; }

    public <T> T withSession(String expectedToken, SessionWork<T> action) throws IOException {
        Scope captured = sessionScope();
        if (!Objects.equals(captured.token(), expectedToken)) throw new IOException("Phiên đăng nhập đã thay đổi.");
        Scope previous = pinnedScope.get();
        pinnedScope.set(captured);
        try { return action.run(); }
        finally {
            if (previous == null) pinnedScope.remove(); else pinnedScope.set(previous);
        }
    }

    protected RemoteService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish) {
        this.client = Objects.requireNonNull(client);
        this.token = Objects.requireNonNull(token);
        this.publish = Objects.requireNonNull(publish);
    }

    protected synchronized Scope sessionScope() throws IOException {
        if (closed) throw new IOException("Dịch vụ đã đóng.");
        Scope pinned = pinnedScope.get();
        if (pinned != null) {
            if (!current(pinned)) throw new IOException("Phiên đăng nhập đã thay đổi.");
            return pinned;
        }
        String value = token.get();
        if (value == null || value.isBlank()) throw new IOException("Cần đăng nhập trước.");
        if (!Objects.equals(activeToken, value)) {
            activeToken = value;
            generation++;
        }
        return new Scope(value, generation);
    }

    protected synchronized boolean current(Scope scope) {
        return generation == scope.generation() && Objects.equals(activeToken, scope.token())
                && Objects.equals(token.get(), scope.token());
    }

    protected Map<String, Object> request(Scope scope, String type, Map<String, Object> payload) throws IOException {
        if (!current(scope)) throw new IOException("Phiên đăng nhập đã thay đổi.");
        ApiResponse response = client.send(new ApiRequest(UUID.randomUUID().toString(), type, scope.token(), payload));
        if (!current(scope)) throw new IOException("Phiên đăng nhập đã thay đổi.");
        if (!response.isSuccess()) {
            if ("UNAUTHORIZED".equals(response.getErrorCode())) {
                apply(scope, () -> unauthorized.accept(scope.token()));
            }
            throw new RemoteException(response.getErrorCode(), response.getMessage());
        }
        return response.getData() == null ? Map.of() : response.getData();
    }

    protected void apply(Scope scope, Runnable update) {
        publish.accept(() -> { if (current(scope)) update.run(); });
    }

    protected void reset(Runnable clear) {
        long revision;
        synchronized (this) {
            activeToken = null;
            revision = ++generation;
        }
        publish.accept(() -> {
            synchronized (this) {
                if (generation != revision) return;
            }
            clear.run();
        });
    }

    protected static List<?> list(Map<?, ?> data, String key) throws IOException {
        if (!(data.get(key) instanceof List<?> values)) throw new IOException("Backend trả thiếu danh sách " + key + ".");
        return values;
    }

    protected static Map<?, ?> object(Object value) throws IOException {
        if (!(value instanceof Map<?, ?> data)) throw new IOException("Backend trả dữ liệu không hợp lệ.");
        return data;
    }

    protected static <T> ValidationResult<T> failure(Exception error) {
        String message = error instanceof RemoteException ? error.getMessage()
                : error instanceof IOException ? "Không thể đồng bộ dữ liệu. Hãy thử lại."
                : "Backend trả dữ liệu không hợp lệ.";
        return ValidationResult.failure(List.of(ValidationError.global(message == null ? "Không thể xử lý yêu cầu." : message)));
    }

    public static final class RemoteException extends IOException {
        private final String code;
        public RemoteException(String code, String message) { super(message); this.code = code; }
        public String getCode() { return code; }
    }
}
