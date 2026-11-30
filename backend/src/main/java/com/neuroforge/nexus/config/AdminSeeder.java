package com.neuroforge.nexus.config;

import com.neuroforge.nexus.entity.Role;
import com.neuroforge.nexus.entity.UserProfile;
import com.neuroforge.nexus.repository.UserProfileRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.UUID;

@Configuration
public class AdminSeeder {

    @Bean
    ApplicationRunner seedAdmin(UserProfileRepository userRepo, PasswordEncoder passwordEncoder) {
        return args -> {
            if (userRepo.existsByEmail("admin@neuroforge.com")) return;
            UserProfile admin = new UserProfile();
            admin.setKeycloakUserId(UUID.randomUUID().toString());
            admin.setFullName("System Admin");
            admin.setEmail("admin@neuroforge.com");
            admin.setPasswordHash(passwordEncoder.encode("Admin@123"));
            admin.setRole(Role.ADMIN);
            userRepo.save(admin);
        };
    }
}
