package com.chatsystem.shared.network;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import com.chatsystem.shared.protocol.ApiRequest;
import com.chatsystem.shared.protocol.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
public class ApiClient {
    private final String host;
    private final boolean tls;
    private final int port;
    private volatile Socket socket;
    private final ObjectMapper objectMapper = new ObjectMapper();
    public ApiClient(String host, int port) {
        this(host, port, false);
    }
    public ApiClient(String host, int port, boolean tls) {
        this.tls = tls;
        this.host = host;
        this.port = port;
    }
    public static ApiClient configured() {
        var properties = new java.util.Properties();
        String config = System.getenv("CHAT_CLIENT_CONFIG");
        if (config != null && !config.isBlank()) {
            try (var input = java.nio.file.Files.newInputStream(java.nio.file.Path.of(config))) {
                properties.load(input);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read CHAT_CLIENT_CONFIG", e);
            }
        }
        return new ApiClient(properties.getProperty("host", "localhost"),
                Integer.parseInt(properties.getProperty("port", "8080")),
                Boolean.parseBoolean(properties.getProperty("tls", "false")));
    }
    public synchronized void connect() throws IOException {
        if (socket != null && socket.isConnected() && !socket.isClosed()) return;
        var address = new java.net.InetSocketAddress(host, port);
        if (!tls && (address.isUnresolved() || !address.getAddress().isLoopbackAddress())) {
            throw new IOException("Remote endpoints require TLS");
        }
        Socket candidate = tls ? javax.net.ssl.SSLSocketFactory.getDefault().createSocket() : new Socket();
        try {
            candidate.connect(address, 5_000);
            candidate.setSoTimeout(15_000);
            if (candidate instanceof javax.net.ssl.SSLSocket secure) {
                var parameters = secure.getSSLParameters();
                parameters.setEndpointIdentificationAlgorithm("HTTPS");
                secure.setSSLParameters(parameters);
                secure.startHandshake();
            }
            socket = candidate;
        } catch (IOException failure) {
            candidate.close();
            throw failure;
        }
    }
    public synchronized ApiResponse send(ApiRequest request) throws IOException {
        String requestJson = objectMapper.writeValueAsString(request);
        try {
            connect();
            var reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            var writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            writer.write(requestJson);
            writer.newLine();
            writer.flush();
            String responseJson = reader.readLine();
            if (responseJson == null) throw new IOException("Backend closed the connection");
            ApiResponse response = objectMapper.readValue(responseJson, ApiResponse.class);
            if (response == null || !java.util.Objects.equals(request.getRequestId(), response.getRequestId())) {
                throw new IOException("Invalid response");
            }
            return response;
        } finally {
            close();
        }
    }
    public synchronized void close() throws IOException {
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }

    public ApiClient fork() { return new ApiClient(host, port, tls); }

    /** Interrupt a pending exchange without waiting for send's monitor during app shutdown. */
    public void cancelPending() {
        Socket current = socket;
        if (current != null) {
            try { current.close(); } catch (IOException ignored) { }
        }
    }
}
