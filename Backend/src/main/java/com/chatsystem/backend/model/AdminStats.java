package com.chatsystem.backend.model;

public class AdminStats {
    public record FriendRow(UserInfo user, long direct, long extended) {
    }
    public record ActivityRow(UserInfo user, long opens, long people, long groups) {
    }
    public record MonthRow(int month, long registrations, long openingUsers) {
    }
}
