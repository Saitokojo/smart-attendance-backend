package com.bbu.attendance.service.impl;

import com.bbu.attendance.dto.AuthResponse;
import com.bbu.attendance.dto.LoginRequest;
import com.bbu.attendance.dto.RegisterRequest;
import com.bbu.attendance.entity.Role;
import com.bbu.attendance.entity.User;
import com.bbu.attendance.repository.RoleRepository;
import com.bbu.attendance.repository.UserRepository;
import com.bbu.attendance.security.JwtService;
import com.bbu.attendance.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = (request.getEmail() != null && !request.getEmail().isBlank())
                ? request.getEmail().toLowerCase().trim() : null;
        String phone = (request.getPhone() != null && !request.getPhone().isBlank())
                ? request.getPhone().trim() : null;
        String studentCode = (request.getStudentCode() != null && !request.getStudentCode().isBlank())
                ? request.getStudentCode().trim().toUpperCase() : null;

        if (email == null && phone == null && studentCode == null) {
            throw new IllegalArgumentException("សូមបញ្ចូលលេខទូរស័ព្ទ Email ឬអត្តលេខកាតនិស្សិត (Phone, Email, or Student ID is required)");
        }

        // 1. ពិនិត្យ Email / Phone / StudentCode ស្ទួន
        if (email != null && userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email នេះត្រូវបានចុះឈ្មោះរួចហើយ! (Email already in use)");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw new IllegalArgumentException("លេខទូរស័ព្ទនេះត្រូវបានចុះឈ្មោះរួចហើយ! (Phone already in use)");
        }
        if (studentCode != null && userRepository.existsByStudentCode(studentCode)) {
            throw new IllegalArgumentException("លេខកូដសម្គាល់សិស្សនេះមានរួចហើយ! (Student code already exists)");
        }

        // 3. ស្វែងរក Role និងការពារ Privilege Escalation (Public Register អនុញ្ញាតតែ STUDENT)
        String roleName = request.getRole().toUpperCase().trim();
        if (!"STUDENT".equals(roleName)) {
            throw new IllegalArgumentException("Public Register អនុញ្ញាតតែ STUDENT ប៉ុណ្ណោះ! គណនី TEACHER/ADMIN ត្រូវបង្កើតដោយ Admin។");
        }

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalArgumentException("មិនស្គាល់ Role: " + roleName));

        // 4. បង្កើត User ថ្មី និង Hash Password ជាមួយ BCrypt
        User user = User.builder()
                .name(request.getName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(role)
                .studentCode(studentCode)
                .phone(phone)
                .dateOfBirth(request.getDateOfBirth())
                .faculty(request.getFaculty())
                .degree(request.getDegree())
                .major(request.getMajor())
                .status("ACTIVE")
                .build();

        User savedUser = userRepository.save(user);

        // 5. បង្កើត JWT Token
        String token = jwtService.generateToken(savedUser);

        return AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .userId(savedUser.getId())
                .name(savedUser.getName())
                .email(savedUser.getEmail())
                .role(savedUser.getRole().getName())
                .studentCode(savedUser.getStudentCode())
                .dateOfBirth(savedUser.getDateOfBirth())
                .faculty(savedUser.getFaculty())
                .degree(savedUser.getDegree())
                .major(savedUser.getMajor())
                .build();
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String identifier = request.getEmail().trim();

        // 1. ផ្ទៀងផ្ទាត់ Email ឬ Student ID (ឧ. TB00081) និង Password តាមរយៈ AuthenticationManager
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(identifier, request.getPassword())
            );
        } catch (BadCredentialsException e) {
            throw new BadCredentialsException("Email/Student ID ឬ Password មិនត្រឹមត្រូវឡើយ! (Invalid credentials)");
        }

        // 2. ទាញយក User ពី Database (តាម Email, Card UID, ឬ លេខទូរស័ព្ទ)
        User user = userRepository.findByIdentifier(identifier)
                .orElseThrow(() -> new IllegalArgumentException("រកមិនឃើញគណនីនេះក្នុងប្រព័ន្ធទេ!"));

        // 3. បង្កើត JWT Token
        String token = jwtService.generateToken(user);

        return AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .userId(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole().getName())
                .studentCode(user.getStudentCode())
                .dateOfBirth(user.getDateOfBirth())
                .faculty(user.getFaculty())
                .degree(user.getDegree())
                .major(user.getMajor())
                .build();
    }
}
