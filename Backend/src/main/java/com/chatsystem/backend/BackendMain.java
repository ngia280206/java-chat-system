package com.chatsystem.backend;

import java.io.IOException;
import java.util.Properties;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.handler.AuthHandler;
import com.chatsystem.backend.repository.ActivityRepository;
import com.chatsystem.backend.repository.UserRepository;
import com.chatsystem.backend.service.AuthService;
import com.chatsystem.backend.service.EmailService;
import com.chatsystem.backend.service.ProfileService;
import com.chatsystem.backend.service.SessionService;

public class BackendMain {
    public static void main(String[] args) throws IOException {
        ConnectionFactory connectionFactory = null;
        try {
            connectionFactory = new ConnectionFactory("database.properties");
        } catch (IOException e) {
            e.printStackTrace();
        }
        Properties emailProperties = new Properties();
        try {
            emailProperties.load(BackendMain.class.getClassLoader().getResourceAsStream("mail.properties"));
        } catch (IOException e) {
            e.printStackTrace();
        }
        EmailService emailService = null;
        try {
            emailService = new EmailService("mail.properties");
        } catch (IOException e) {
            e.printStackTrace();
        }
        UserRepository userRepository = new UserRepository(connectionFactory);
        ActivityRepository activityRepository = new ActivityRepository(connectionFactory);
        SessionService sessionService = new SessionService(userRepository);
        AuthService authService = new AuthService(userRepository, sessionService, activityRepository, emailService);
        ProfileService profileService = new ProfileService(userRepository, sessionService);
        AuthHandler authHandler = new AuthHandler(authService, profileService);
        
    }
}
