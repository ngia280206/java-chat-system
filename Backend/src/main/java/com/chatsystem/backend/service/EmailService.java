package com.chatsystem.backend.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

public class EmailService {
    private final Properties mailConfig;
    public EmailService(String mailConfigFilePath) throws IOException {
        this.mailConfig = new Properties();
        try (var input = Files.newInputStream(Path.of(mailConfigFilePath))) {
            this.mailConfig.load(input);
        }
    }

    public void sendResetPassword(String email, String generatedPassword) throws IOException {
        Session session = Session.getInstance(mailConfig);
        MimeMessage message = new MimeMessage(session);

        try {
            message.setFrom(new InternetAddress(mailConfig.getProperty("mail.from")));
            message.addRecipient(Message.RecipientType.TO, new InternetAddress(email));
            message.setSubject("Password Reset");
            message.setText("Your password has been reset. Your new password is: " + generatedPassword);

            String sender = mailConfig.getProperty("mail.username");
            String appPassword = mailConfig.getProperty("mail.password");
            Transport.send(message, sender, appPassword);
        } catch (MessagingException e) {
            throw new IOException("Failed to send email: " + e.getMessage(), e);
        }
    }
    public void sendWelcomeEmail(String email, String fullName) throws IOException {
        Session session = Session.getInstance(mailConfig);
        MimeMessage message = new MimeMessage(session);

        try {
            message.setFrom(new InternetAddress(mailConfig.getProperty("mail.from")));
            message.addRecipient(Message.RecipientType.TO, new InternetAddress(email));
            message.setSubject("Welcome to ChatSystem");
            message.setText("Hello " + fullName + ",\n\nWelcome to ChatSystem! We're excited to have you on board.\n\nBest regards,\nThe ChatSystem Team");

            String sender = mailConfig.getProperty("mail.username");
            String appPassword = mailConfig.getProperty("mail.password");
            Transport.send(message, sender, appPassword);
        } catch (MessagingException e) {
            throw new IOException("Failed to send email: " + e.getMessage(), e);
        }
    }
}
