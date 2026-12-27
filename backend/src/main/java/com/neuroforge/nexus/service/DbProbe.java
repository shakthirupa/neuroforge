package com.neuroforge.nexus.service;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

@Component
public class DbProbe {

    public record Ping(boolean up, long latencyMs, String error) {}

    private final DataSource dataSource;

    public DbProbe(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Ping ping() {
        long start = System.nanoTime();
        try (Connection c = dataSource.getConnection()) {
            boolean valid = c.isValid(2);
            long ms = (System.nanoTime() - start) / 1_000_000;
            return new Ping(valid, ms, valid ? null : "Connection reported invalid");
        } catch (Exception e) {
            long ms = (System.nanoTime() - start) / 1_000_000;
            return new Ping(false, ms, e.getMessage());
        }
    }

    public String jdbcUrl() {
        try (Connection c = dataSource.getConnection()) {
            return c.getMetaData().getURL();
        } catch (Exception e) {
            return null;
        }
    }
}
