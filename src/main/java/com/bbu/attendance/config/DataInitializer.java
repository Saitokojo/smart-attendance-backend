package com.bbu.attendance.config;

import com.bbu.attendance.entity.Role;
import com.bbu.attendance.entity.User;
import com.bbu.attendance.repository.RoleRepository;
import com.bbu.attendance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:admin@bbu.edu.kh}")
    private String adminEmail;

    @Value("${app.admin.initial-password:}")
    private String configuredAdminPassword;

    @Override
    public void run(String... args) {
        // 1. បង្កើត Roles លំនាំដើមស្វ័យប្រវត្តិពេល Run ដំបូង បើមិនទាន់មានក្នុង Database
        List<String> defaultRoles = List.of("STUDENT", "TEACHER", "ADMIN");

        for (String roleName : defaultRoles) {
            if (!roleRepository.existsByName(roleName)) {
                Role role = Role.builder()
                        .name(roleName)
                        .description("តួនាទីជា " + roleName + " ក្នុងប្រព័ន្ធវត្តមាន")
                        .build();
                roleRepository.save(role);
                log.info(">>> [AUTO-SEED] បានបង្កើត Role ដោយស្វ័យប្រវត្តិ: {}", roleName);
            }
        }

        // 2. បង្កើតគណនី Admin ដំបូងស្វ័យប្រវត្តិ (Initial System Admin) ដោយមិនប្រើ Hardcoded Password
        if (!userRepository.existsByEmail(adminEmail)) {
            Role adminRole = roleRepository.findByName("ADMIN")
                    .orElseThrow(() -> new IllegalStateException("មិនឃើញ Role ADMIN ពេល Auto-seed"));

            boolean generated = (configuredAdminPassword == null || configuredAdminPassword.isBlank());
            String rawPassword = generated ? generateOneTimePassword() : configuredAdminPassword;

            User adminUser = User.builder()
                    .name("System Administrator")
                    .email(adminEmail)
                    .passwordHash(passwordEncoder.encode(rawPassword))
                    .role(adminRole)
                    .employeeCode("BBU-ADM-000")
                    .phone("012345679")
                    .status("ACTIVE")
                    .build();

            userRepository.save(adminUser);
            log.info(">>> [AUTO-SEED] បានបង្កើតគណនី Admin ដំបូង: {}", adminEmail);
            if (generated) {
                log.warn(">>> [AUTO-SEED] Generated one-time Admin password (change immediately): {}", rawPassword);
            }
        }
    }

    private String generateOneTimePassword() {
        byte[] bytes = new byte[12];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
