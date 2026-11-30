package com.chatsystem.backend;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.handler.AuthHandler;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.repository.ActivityRepository;
import com.chatsystem.backend.repository.UserRepository;
import com.chatsystem.backend.service.AuthService;
import com.chatsystem.backend.service.EmailService;
import com.chatsystem.backend.service.ProfileService;
import com.chatsystem.backend.service.SessionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

public class BackendMain {
    public static void main(String[] args) throws IOException {
        
        ConnectionFactory connectionFactory = new ConnectionFactory(System.getenv().getOrDefault("CHAT_DB_CONFIG", "Backend/config/database.properties"));
        EmailService emailService = new EmailService(System.getenv().getOrDefault("CHAT_MAIL_CONFIG", "Backend/config/mail.properties"));

        UserRepository userRepository = new UserRepository(connectionFactory);
        ActivityRepository activityRepository = new ActivityRepository(connectionFactory);
        SessionService sessionService = new SessionService(userRepository);
        AuthService authService = new AuthService(userRepository, sessionService, activityRepository, emailService);
        ProfileService profileService = new ProfileService(userRepository, sessionService);
        AuthHandler authHandler = new AuthHandler(authService, profileService);
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule()).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        int port = Integer.parseInt(System.getenv().getOrDefault("CHAT_SERVER_PORT", "8080"));
        boolean tls = Boolean.parseBoolean(System.getenv("CHAT_SERVER_TLS"));
        var factory = tls ? javax.net.ssl.SSLServerSocketFactory.getDefault() : javax.net.ServerSocketFactory.getDefault();
        var workers = new java.util.concurrent.ThreadPoolExecutor(0, 32, 30, java.util.concurrent.TimeUnit.SECONDS,
                new java.util.concurrent.SynchronousQueue<>());
        try (ServerSocket server = factory.createServerSocket(port, 50,
                tls ? null : java.net.InetAddress.getLoopbackAddress())) {
            System.out.println("Backend listening on port " + server.getLocalPort());
            while (true) {
                Socket client = server.accept();
                try { workers.execute(() -> serve(client, objectMapper, authHandler)); }
                catch (java.util.concurrent.RejectedExecutionException busy) { client.close(); }
            }
        } finally {
            workers.shutdownNow();
        }
    }

    private static void serve(Socket client, ObjectMapper objectMapper, AuthHandler authHandler) {
        try (client;
             var reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
             var writer = new BufferedWriter(new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8))) {
            client.setSoTimeout(15000);
            String line;
            while ((line = reader.readLine()) != null) {
                ApiResponse response;
                try {
                    ApiRequest request = objectMapper.readValue(line, ApiRequest.class);
                    if (request == null) {
                        response = new ApiResponse(null,false,null,"Invalid request format","Request must be a json object");
                    } else {
                        response = authHandler.handle(request);
                    }
                } catch (JsonProcessingException e) {
                    response = new ApiResponse(null, false, null, "INVALID_JSON", "Request must be valid JSON");
                }
                writer.write(objectMapper.writeValueAsString(response));
                writer.newLine();
                writer.flush();
            }
        } catch (IOException e) {
            System.err.println("Client disconnected: " + e.getMessage());
        }
    }
}
