package com.chatsystem.backend.repository;

import com.chatsystem.backend.database.ConnectionFactory;

public class ReportRepository {
    private final ConnectionFactory factory;

    public ReportRepository(ConnectionFactory factory) {
        this.factory = factory;
    }
}
