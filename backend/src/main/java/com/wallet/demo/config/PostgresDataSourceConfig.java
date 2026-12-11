package com.wallet.demo.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

@Configuration
@Profile("postgres")
public class PostgresDataSourceConfig {

    @Bean
    public DataSource dataSource(Environment environment) {
        HikariConfig config = new HikariConfig();
        config.setDriverClassName("org.postgresql.Driver");
        config.setMaximumPoolSize(5);

        String databaseUrl = environment.getProperty("DATABASE_URL");
        if (databaseUrl != null && !databaseUrl.isBlank()) {
            DatabaseConnection connection = parseDatabaseUrl(databaseUrl);
            config.setJdbcUrl(connection.jdbcUrl());
            config.setUsername(connection.username());
            config.setPassword(connection.password());
        } else {
            config.setJdbcUrl(environment.getRequiredProperty("spring.datasource.url"));
            config.setUsername(environment.getProperty("spring.datasource.username", "wallet_user"));
            config.setPassword(environment.getProperty("spring.datasource.password", ""));
        }
        return new HikariDataSource(config);
    }

    static DatabaseConnection parseDatabaseUrl(String databaseUrl) {
        URI uri;
        try {
            uri = URI.create(databaseUrl);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("DATABASE_URL must be a valid PostgreSQL connection URI", ex);
        }

        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("postgres") && !scheme.equalsIgnoreCase("postgresql"))
                || uri.getRawUserInfo() == null || uri.getRawPath() == null || uri.getRawPath().length() < 2
                || uri.getHost() == null) {
            throw new IllegalStateException("DATABASE_URL must include a PostgreSQL scheme, host, database, and credentials");
        }

        String userInfo = uri.getRawUserInfo();
        int separator = userInfo.indexOf(':');
        if (separator <= 0) {
            throw new IllegalStateException("DATABASE_URL must include a PostgreSQL username and password");
        }
        String authority = uri.getRawAuthority();
        String hostAndPort = authority.substring(authority.lastIndexOf('@') + 1);
        String jdbcUrl = "jdbc:postgresql://" + hostAndPort + uri.getRawPath()
                + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        return new DatabaseConnection(
                jdbcUrl,
                decodeUriComponent(userInfo.substring(0, separator)),
                decodeUriComponent(userInfo.substring(separator + 1))
        );
    }

    private static String decodeUriComponent(String value) {
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }

    record DatabaseConnection(String jdbcUrl, String username, String password) {
    }
}
