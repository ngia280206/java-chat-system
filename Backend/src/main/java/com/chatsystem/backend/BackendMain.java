package com.chatsystem.backend;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.handler.AuthHandler;
import com.chatsystem.backend.handler.AdminHandler;
import com.chatsystem.backend.handler.ReportHandler;
import com.chatsystem.backend.handler.AssistantHandler;
import com.chatsystem.backend.handler.ChatHandler;
import com.chatsystem.backend.handler.EntityHandler;
import com.chatsystem.backend.handler.PresenceHandler;
import com.chatsystem.backend.handler.RequestRouter;
import com.chatsystem.backend.handler.SocialHandler;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.repository.ActivityRepository;
import com.chatsystem.backend.repository.AdminRepository;
import com.chatsystem.backend.repository.ReportRepository;
import com.chatsystem.backend.repository.StatisticsRepository;
import com.chatsystem.backend.repository.ConversationRepository;
import com.chatsystem.backend.repository.DeviceRepository;
import com.chatsystem.backend.repository.EntityMessageRepository;
import com.chatsystem.backend.repository.EntityRepository;
import com.chatsystem.backend.repository.EntityThreadRepository;
import com.chatsystem.backend.repository.GroupKeyRepository;
import com.chatsystem.backend.repository.MessageRepository;
import com.chatsystem.backend.repository.SocialRepository;
import com.chatsystem.backend.repository.UserRepository;
import com.chatsystem.backend.service.AuthService;
import com.chatsystem.backend.service.AdminService;
import com.chatsystem.backend.service.ReportService;
import com.chatsystem.backend.service.AssistantService;
import com.chatsystem.backend.service.ChatService;
import com.chatsystem.backend.service.EmailService;
import com.chatsystem.backend.service.EntityService;
import com.chatsystem.backend.service.GroupService;
import com.chatsystem.backend.service.PresenceService;
import com.chatsystem.backend.service.ProfileService;
import com.chatsystem.backend.service.SessionService;
import com.chatsystem.backend.service.SocialService;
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
        DeviceRepository deviceRepository = new DeviceRepository(connectionFactory);
        GroupKeyRepository groupKeyRepository = new GroupKeyRepository(connectionFactory);
        SessionService sessionService = new SessionService(userRepository, deviceRepository);
        AuthService authService = new AuthService(userRepository, sessionService, activityRepository, emailService);
        ProfileService profileService = new ProfileService(userRepository, sessionService);
        AuthHandler authHandler = new AuthHandler(authService, profileService);
        SocialRepository socialRepository = new SocialRepository(connectionFactory);
        ConversationRepository conversationRepository = new ConversationRepository(connectionFactory);
        MessageRepository messageRepository = new MessageRepository(connectionFactory);
        PresenceService presenceService = new PresenceService(sessionService, Clock.systemUTC(), Duration.ofSeconds(30));
        SocialService socialService = new SocialService(socialRepository, sessionService, presenceService);
        ChatService chatService = new ChatService(conversationRepository, messageRepository, sessionService, groupKeyRepository);
        GroupService groupService = new GroupService(conversationRepository, sessionService,
                deviceRepository, groupKeyRepository, socialRepository);
        EntityService entityService = new EntityService(connectionFactory, new EntityRepository(connectionFactory),
                new EntityThreadRepository(connectionFactory), new EntityMessageRepository(connectionFactory),
                sessionService, presenceService);
        AdminService adminService = new AdminService(new AdminRepository(connectionFactory), userRepository,
                new StatisticsRepository(connectionFactory), sessionService, entityService);
        ReportService reportService = new ReportService(new ReportRepository(connectionFactory), messageRepository,
                sessionService, entityService);
        AssistantService assistantService = new AssistantService(sessionService);
        RequestRouter router = new RequestRouter(authHandler, new SocialHandler(socialService),
                new ChatHandler(chatService, groupService, sessionService),
                new PresenceHandler(presenceService, sessionService, entityService),
                new AdminHandler(adminService), new ReportHandler(reportService), new AssistantHandler(assistantService),
                new EntityHandler(entityService));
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
                try { workers.execute(() -> serve(client, objectMapper, router)); }
                catch (java.util.concurrent.RejectedExecutionException busy) { client.close(); }
            }
        } finally {
            workers.shutdownNow();
        }
    }

    private static void serve(Socket client, ObjectMapper objectMapper, RequestRouter router) {
        try (client;
             var reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
             var writer = new BufferedWriter(new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8))) {
            client.setSoTimeout(15000);
            String line;
            while ((line = reader.readLine()) != null) {
                ApiResponse response;
                try {
                    ApiRequest request = objectMapper.readValue(line, ApiRequest.class);
                    response = router.handle(request);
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
