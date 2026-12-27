package com.neuroforge.nexus;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class NexusApplication {
    public static void main(String[] args) {
        // PostgreSQL may not recognize the legacy Java alias on Windows.
        if ("Asia/Calcutta".equals(java.util.TimeZone.getDefault().getID())) {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Kolkata"));
        }
        SpringApplication.run(NexusApplication.class, args);
    }
}
