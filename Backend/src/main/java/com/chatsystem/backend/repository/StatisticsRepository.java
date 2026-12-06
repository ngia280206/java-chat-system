package com.chatsystem.backend.repository;

import com.chatsystem.backend.database.ConnectionFactory;

public class StatisticsRepository {
    private final ConnectionFactory factory;

    public StatisticsRepository(ConnectionFactory factory) {
        this.factory = factory;
    }
}
