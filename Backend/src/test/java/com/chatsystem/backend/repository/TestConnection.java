package com.chatsystem.backend.repository;

import com.chatsystem.backend.database.ConnectionFactory;

public class TestConnection {
    public static void main(String[] args) throws Exception {
        var factory = new ConnectionFactory(System.getenv().getOrDefault("CHAT_DB_CONFIG", "Backend/config/database.properties"));
        try (var connection = factory.getConnection();
             var query = connection.prepareStatement("SELECT username, email, full_name, system_role FROM chat.users ORDER BY user_id");
             var rows = query.executeQuery()) {
            while (rows.next()) {
                System.out.printf("%s | %s | %s | %s%n", rows.getString(1), rows.getString(2),
                        rows.getString(3), rows.getString(4));
            }
        }
    }
}
