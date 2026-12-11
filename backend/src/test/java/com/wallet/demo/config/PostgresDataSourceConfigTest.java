package com.wallet.demo.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PostgresDataSourceConfigTest {

    @Test
    void parsesRenderPostgresConnectionStringAndEscapedCredentials() {
        PostgresDataSourceConfig.DatabaseConnection connection =
                PostgresDataSourceConfig.parseDatabaseUrl(
                        "postgresql://trip_user:p%40ss%2Bword@db.example.com:5432/kerala?sslmode=require");

        assertEquals("jdbc:postgresql://db.example.com:5432/kerala?sslmode=require", connection.jdbcUrl());
        assertEquals("trip_user", connection.username());
        assertEquals("p@ss+word", connection.password());
    }

    @Test
    void rejectsNonPostgresDatabaseUrls() {
        assertThrows(IllegalStateException.class,
                () -> PostgresDataSourceConfig.parseDatabaseUrl("mysql://user:pass@db.example.com/trips"));
    }
}
